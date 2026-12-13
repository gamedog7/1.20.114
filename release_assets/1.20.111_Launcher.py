import sys
import os
import re
import json
import platform
import subprocess
import threading
import uuid
import shutil
from concurrent.futures import ThreadPoolExecutor, as_completed
import requests

from PyQt5.QtWidgets import (
    QApplication, QMainWindow, QWidget, QVBoxLayout, QHBoxLayout,
    QLabel, QPushButton, QComboBox, QLineEdit, QTabWidget,
    QTableWidget, QTableWidgetItem, QHeaderView, QProgressBar,
    QTextEdit, QSpinBox, QFileDialog, QMessageBox, QFrame
)
from PyQt5.QtCore import Qt, pyqtSignal, QObject
from PyQt5.QtGui import QFont, QColor

# PCL2-compatible domestic mirrors (BMCLAPI + MCIM)
BMCLAPI_ROOT = "https://bmclapi2.bangbang93.com"
MCIM_MODRINTH = "https://mod.mcimirror.top/modrinth/v2"
OFFICIAL_MODRINTH = "https://api.modrinth.com/v2"
MCIM_CURSEFORGE = "https://mod.mcimirror.top/curseforge/v1"

DARK_STYLESHEET = """
QMainWindow, QWidget {
    background-color: #14171c;
    color: #e6edf3;
    font-family: "Microsoft YaHei UI", "Segoe UI", sans-serif;
    font-size: 13px;
}
QTabWidget::pane {
    border: 1px solid #2a313c;
    background: #1a1f26;
    border-radius: 6px;
}
QTabBar::tab {
    background: #14171c;
    color: #9ba6b4;
    padding: 10px 20px;
    border-top-left-radius: 6px;
    border-top-right-radius: 6px;
    margin-right: 4px;
    font-weight: bold;
}
QTabBar::tab:selected {
    background: #1a1f26;
    color: #4cc2ff;
    border-bottom: 2px solid #4cc2ff;
}
QPushButton {
    background-color: #238636;
    color: white;
    border: none;
    padding: 8px 16px;
    border-radius: 6px;
    font-weight: bold;
}
QPushButton:hover { background-color: #2ea043; }
QPushButton:disabled { background-color: #2a313c; color: #6e7681; }
QPushButton#secondaryBtn {
    background-color: #21262d;
    border: 1px solid #30363d;
    color: #c9d1d9;
}
QPushButton#secondaryBtn:hover { background-color: #30363d; }
QPushButton#launchBtn {
    background-color: #1f6feb;
    font-size: 16px;
    padding: 14px 28px;
    border-radius: 8px;
}
QPushButton#launchBtn:hover { background-color: #388bfd; }
QLineEdit, QComboBox, QSpinBox, QTextEdit {
    background-color: #0d1117;
    border: 1px solid #30363d;
    border-radius: 5px;
    padding: 6px 10px;
    color: #e6edf3;
}
QTableWidget {
    background-color: #0d1117;
    border: 1px solid #30363d;
    gridline-color: #21262d;
    selection-background-color: #1f6feb;
}
QHeaderView::section {
    background-color: #161b22;
    color: #8b949e;
    padding: 6px;
    border: none;
    border-bottom: 1px solid #30363d;
}
QProgressBar {
    background-color: #0d1117;
    border: 1px solid #30363d;
    border-radius: 5px;
    text-align: center;
    height: 18px;
}
QProgressBar::chunk {
    background-color: #1f6feb;
    border-radius: 4px;
}
"""


class Signals(QObject):
    log = pyqtSignal(str)
    progress = pyqtSignal(int, int, str)
    versions_loaded = pyqtSignal(list)
    search_results = pyqtSignal(list, str)
    finished = pyqtSignal(bool, str)


def default_mc_dir():
    here = os.path.dirname(os.path.abspath(__file__))
    if os.path.isdir(os.path.join(here, "versions")):
        return here
    return r"c:\chenjingshuo01\myworldccs\.minecraft"


def get_java_major_version(java_exe):
    if not java_exe:
        return None
    try:
        flags = getattr(subprocess, "CREATE_NO_WINDOW", 0)
        res = subprocess.run(
            [java_exe, "-version"],
            capture_output=True,
            text=True,
            timeout=5,
            creationflags=flags,
        )
        out = (res.stderr or "") + "\n" + (res.stdout or "")
        m = re.search(r'version\s+"(\d+)(?:\.(\d+))?', out)
        if m:
            major = int(m.group(1))
            if major == 1 and m.group(2):
                return int(m.group(2))
            return major
    except Exception:
        pass
    return None


def find_java(min_major=17):
    candidates = []
    seen = set()

    def add_candidate(path):
        if not path:
            return
        norm = os.path.normcase(os.path.abspath(path))
        if norm not in seen and os.path.isfile(path):
            seen.add(norm)
            candidates.append(path)

    java_home = os.environ.get("JAVA_HOME")
    if java_home:
        add_candidate(os.path.join(java_home, "bin", "javaw.exe"))
        add_candidate(os.path.join(java_home, "bin", "java.exe"))

    search_roots = [
        r"C:\Program Files\Eclipse Adoptium",
        r"C:\Program Files\Microsoft",
        r"C:\Program Files\Java",
        r"C:\Program Files\BellSoft",
        r"C:\Program Files\Zulu",
        r"C:\Program Files\Amazon Corretto",
        os.path.join(default_mc_dir(), "runtime"),
        os.path.expandvars(r"%LOCALAPPDATA%\Programs"),
    ]
    for root in search_roots:
        if not os.path.isdir(root):
            continue
        for dirpath, dirnames, filenames in os.walk(root):
            rel_depth = dirpath[len(root):].count(os.sep)
            if rel_depth > 3:
                dirnames[:] = []
                continue
            for exe in ("javaw.exe", "java.exe"):
                if exe in filenames:
                    add_candidate(os.path.join(dirpath, exe))

    for name in ("javaw", "java"):
        add_candidate(shutil.which(name))

    scored = []
    for path in candidates:
        major = get_java_major_version(path)
        if major is None:
            continue
        is_javaw = os.path.basename(path).lower().startswith("javaw")
        is_wrapper = "java8path" in path.lower() or "javapath" in path.lower()
        # Prefer Java >= min_major, LTS 17..21 first, javaw over java, and real JDK over wrapper
        scored.append((
            1 if major >= min_major else 0,
            1 if 17 <= major <= 21 else 0,
            0 if is_wrapper else 1,
            1 if is_javaw else 0,
            major,
            path,
        ))

    if scored:
        scored.sort(reverse=True)
        return scored[0][-1]
    return "java"


def check_rules(rules):
    if not rules:
        return True
    allowed = False
    for r in rules:
        action = r.get("action") == "allow"
        os_info = r.get("os")
        if os_info:
            if os_info.get("name") != "windows":
                continue
        if r.get("features"):
            continue
        allowed = action
    return allowed


def map_bmcl_url(url: str) -> str:
    if not url:
        return url
    replacements = [
        ("https://launchermeta.mojang.com", BMCLAPI_ROOT),
        ("https://piston-meta.mojang.com", BMCLAPI_ROOT),
        ("https://piston-data.mojang.com", BMCLAPI_ROOT),
        ("https://launcher.mojang.com", BMCLAPI_ROOT),
        ("https://resources.download.minecraft.net", f"{BMCLAPI_ROOT}/assets"),
        ("https://libraries.minecraft.net", f"{BMCLAPI_ROOT}/maven"),
    ]
    for src, dst in replacements:
        if url.startswith(src):
            return url.replace(src, dst, 1)
    return url


class LauncherWindow(QMainWindow):
    def __init__(self):
        super().__init__()
        self.setWindowTitle("MC 1.20.114红石模板更新 专属启动器 (PCL2 镜像源 | 无补全校验)")
        self.resize(980, 660)
        self.mc_dir = default_mc_dir()
        self.signals = Signals()
        self.vanilla_manifest = []
        self.current_results = []

        self.signals.log.connect(self.append_log)
        self.signals.progress.connect(self.update_progress)
        self.signals.versions_loaded.connect(self.on_versions_loaded)
        self.signals.search_results.connect(self.on_search_results)
        self.signals.finished.connect(self.on_task_finished)

        self.init_ui()
        self.refresh_local_versions()

    def init_ui(self):
        central = QWidget()
        self.setCentralWidget(central)
        root = QVBoxLayout(central)
        root.setContentsMargins(14, 14, 14, 14)
        root.setSpacing(10)

        # Header
        hdr = QHBoxLayout()
        title = QLabel("Minecraft 1.20.114红石模板更新 启动器")
        title.setFont(QFont("Microsoft YaHei UI", 16, QFont.Bold))
        title.setStyleSheet("color: #4cc2ff;")
        hdr.addWidget(title)
        hdr.addStretch()
        badge = QLabel("镜像源: PCL2 (BMCLAPI / MCIM) | 启动模式: 跳过文件补全校验")
        badge.setStyleSheet("color: #7ee787; background: #132a1d; padding: 5px 10px; border-radius: 4px;")
        hdr.addWidget(badge)
        root.addLayout(hdr)

        self.tabs = QTabWidget()
        root.addWidget(self.tabs, 1)

        self.build_launch_tab()
        self.build_vanilla_dl_tab()
        self.build_resource_dl_tab()
        self.build_settings_tab()

        # Bottom Progress + Log
        self.progress_bar = QProgressBar()
        self.progress_bar.setValue(0)
        self.progress_bar.setFormat("就绪")
        root.addWidget(self.progress_bar)

        self.log_box = QTextEdit()
        self.log_box.setReadOnly(True)
        self.log_box.setMaximumHeight(115)
        root.addWidget(self.log_box)

    def build_launch_tab(self):
        tab = QWidget()
        lay = QVBoxLayout(tab)
        lay.setSpacing(14)

        card = QFrame()
        card.setStyleSheet("background: #0d1117; border: 1px solid #30363d; border-radius: 8px; padding: 14px;")
        cl = QVBoxLayout(card)

        info = QLabel(
            "内置 1.20.114红石模板更新 已就绪（含枪械库 + 地铁与海陆空交通 + 防空导弹 + 18款红石模板召唤器）：\n"
            "• 红石大炮与轨道武器：经典水流TNT大炮、超远程8联装重炮、全自动连发机关炮、箭矢加特林、烟花礼炮、迫击炮、天际轨道炮、TNT矩阵阵\n"
            "• 复杂红石机关与电路：2x2/3x3粘性活塞门、隐藏式弹射楼梯、4组物品分类机、自动甘蔗农场、粘液块飞行器、多档位时钟、T触发器与密码锁\n"
            "• 在创造模式“功能方块”物品栏获取红石模板召唤器，右键地面一键生成（Shift+右键预览），本启动器跳过哈希校验直接启动本地版本。"
        )
        info.setWordWrap(True)
        info.setStyleSheet("border: none; color: #c9d1d9; line-height: 1.5;")
        cl.addWidget(info)
        lay.addWidget(card)

        row1 = QHBoxLayout()
        row1.addWidget(QLabel("选择本地版本:"))
        self.ver_combo = QComboBox()
        self.ver_combo.setMinimumWidth(260)
        row1.addWidget(self.ver_combo, 1)
        btn_ref = QPushButton("刷新版本")
        btn_ref.setObjectName("secondaryBtn")
        btn_ref.clicked.connect(self.refresh_local_versions)
        row1.addWidget(btn_ref)
        lay.addLayout(row1)

        row2 = QHBoxLayout()
        row2.addWidget(QLabel("离线玩家名:"))
        self.username_edit = QLineEdit("Steve")
        row2.addWidget(self.username_edit, 1)
        row2.addWidget(QLabel("最大内存 (MB):"))
        self.mem_spin = QSpinBox()
        self.mem_spin.setRange(1024, 32768)
        self.mem_spin.setSingleStep(512)
        self.mem_spin.setValue(4096)
        row2.addWidget(self.mem_spin)
        lay.addLayout(row2)

        lay.addStretch()

        self.launch_btn = QPushButton("立即启动游戏 (无补全直接启动)")
        self.launch_btn.setObjectName("launchBtn")
        self.launch_btn.clicked.connect(self.launch_game)
        lay.addWidget(self.launch_btn)

        self.tabs.addTab(tab, "启动游戏")

    def build_vanilla_dl_tab(self):
        tab = QWidget()
        lay = QVBoxLayout(tab)

        top = QHBoxLayout()
        self.vanilla_filter = QComboBox()
        self.vanilla_filter.addItems(["全部正式版 (Release)", "全部快照版 (Snapshot)", "全部版本"])
        self.vanilla_filter.currentIndexChanged.connect(self.filter_vanilla_table)
        top.addWidget(self.vanilla_filter)

        self.vanilla_search = QLineEdit()
        self.vanilla_search.setPlaceholderText("输入版本号过滤，例如 1.20.1")
        self.vanilla_search.textChanged.connect(self.filter_vanilla_table)
        top.addWidget(self.vanilla_search, 1)

        btn_fetch = QPushButton("从 PCL2 源拉取版本列表")
        btn_fetch.clicked.connect(self.fetch_vanilla_versions)
        top.addWidget(btn_fetch)
        lay.addLayout(top)

        self.vanilla_table = QTableWidget(0, 3)
        self.vanilla_table.setHorizontalHeaderLabels(["版本号", "类型", "发布时间"])
        self.vanilla_table.horizontalHeader().setSectionResizeMode(QHeaderView.Stretch)
        self.vanilla_table.setSelectionBehavior(QTableWidget.SelectRows)
        lay.addWidget(self.vanilla_table, 1)

        btn_dl = QPushButton("下载选中原版游戏 (使用 BMCLAPI 加速)")
        btn_dl.clicked.connect(self.download_selected_vanilla)
        lay.addWidget(btn_dl)

        self.tabs.addTab(tab, "原版游戏下载 (PCL2源)")

    def build_resource_dl_tab(self):
        tab = QWidget()
        lay = QVBoxLayout(tab)

        top = QHBoxLayout()
        self.res_source = QComboBox()
        self.res_source.addItems(["Modrinth (MCIM镜像)", "CurseForge (MCIM镜像)"])
        top.addWidget(self.res_source)

        self.res_type = QComboBox()
        self.res_type.addItems(["资源包 (Resource Pack)", "光影 (Shader)", "整合包 (Modpack)", "模组 (Mod)"])
        top.addWidget(self.res_type)

        self.res_ver = QLineEdit("1.20")
        self.res_ver.setMaximumWidth(80)
        self.res_ver.setPlaceholderText("MC版本")
        top.addWidget(self.res_ver)

        self.res_query = QLineEdit()
        self.res_query.setPlaceholderText("搜索资源名称（如 Faithful / Complementary / Guns）...")
        self.res_query.returnPressed.connect(self.search_resources)
        top.addWidget(self.res_query, 1)

        btn_s = QPushButton("搜索资源")
        btn_s.clicked.connect(self.search_resources)
        top.addWidget(btn_s)
        lay.addLayout(top)

        self.res_table = QTableWidget(0, 4)
        self.res_table.setHorizontalHeaderLabels(["名称", "作者", "下载量", "简介"])
        self.res_table.horizontalHeader().setSectionResizeMode(0, QHeaderView.ResizeToContents)
        self.res_table.horizontalHeader().setSectionResizeMode(1, QHeaderView.ResizeToContents)
        self.res_table.horizontalHeader().setSectionResizeMode(2, QHeaderView.ResizeToContents)
        self.res_table.horizontalHeader().setSectionResizeMode(3, QHeaderView.Stretch)
        self.res_table.setSelectionBehavior(QTableWidget.SelectRows)
        lay.addWidget(self.res_table, 1)

        btn_dl_res = QPushButton("下载选中资源到游戏目录")
        btn_dl_res.clicked.connect(self.download_selected_resource)
        lay.addWidget(btn_dl_res)

        self.tabs.addTab(tab, "Modrinth / CurseForge 资源下载")

    def build_settings_tab(self):
        tab = QWidget()
        lay = QVBoxLayout(tab)

        r1 = QHBoxLayout()
        r1.addWidget(QLabel(".minecraft 目录:"))
        self.mc_dir_edit = QLineEdit(self.mc_dir)
        r1.addWidget(self.mc_dir_edit, 1)
        b1 = QPushButton("浏览")
        b1.setObjectName("secondaryBtn")
        b1.clicked.connect(self.browse_mc_dir)
        r1.addWidget(b1)
        lay.addLayout(r1)

        r2 = QHBoxLayout()
        r2.addWidget(QLabel("Java 路径:"))
        self.java_edit = QLineEdit(find_java())
        r2.addWidget(self.java_edit, 1)
        b2 = QPushButton("浏览")
        b2.setObjectName("secondaryBtn")
        b2.clicked.connect(self.browse_java)
        r2.addWidget(b2)
        lay.addLayout(r2)

        lay.addStretch()
        self.tabs.addTab(tab, "设置")

    def append_log(self, text):
        self.log_box.append(text)

    def update_progress(self, cur, total, msg):
        if total > 0:
            self.progress_bar.setMaximum(total)
            self.progress_bar.setValue(cur)
        self.progress_bar.setFormat(f"{msg} ({cur}/{total})" if total > 0 else msg)

    def on_task_finished(self, ok, msg):
        self.progress_bar.setFormat(msg)
        if ok:
            self.append_log(f"[完成] {msg}")
        else:
            self.append_log(f"[错误] {msg}")
            QMessageBox.warning(self, "提示", msg)

    def browse_mc_dir(self):
        d = QFileDialog.getExistingDirectory(self, "选择 .minecraft 目录", self.mc_dir)
        if d:
            self.mc_dir = d
            self.mc_dir_edit.setText(d)
            self.refresh_local_versions()

    def browse_java(self):
        f, _ = QFileDialog.getOpenFileName(self, "选择 java.exe / javaw.exe", "", "Executable (*.exe)")
        if f:
            self.java_edit.setText(f)

    def refresh_local_versions(self):
        self.mc_dir = self.mc_dir_edit.text().strip() or self.mc_dir
        vdir = os.path.join(self.mc_dir, "versions")
        self.ver_combo.clear()
        if os.path.isdir(vdir):
            items = sorted([d for d in os.listdir(vdir) if os.path.isfile(os.path.join(vdir, d, f"{d}.json"))])
            self.ver_combo.addItems(items)
            idx = self.ver_combo.findText("1.20.114红石模板更新")
            if idx < 0:
                idx = self.ver_combo.findText("1.20.113防空加导弹更新")
            if idx < 0:
                idx = self.ver_combo.findText("1.20.112交通更新")
            if idx < 0:
                idx = self.ver_combo.findText("1.20.111")
            if idx >= 0:
                self.ver_combo.setCurrentIndex(idx)
        self.append_log(f"已扫描本地版本: {self.ver_combo.count()} 个")

    def launch_game(self):
        ver = self.ver_combo.currentText().strip()
        if not ver:
            QMessageBox.warning(self, "提示", "未找到可启动的版本！")
            return
        vpath = os.path.join(self.mc_dir, "versions", ver)
        jpath = os.path.join(vpath, f"{ver}.json")
        jar_path = os.path.join(vpath, f"{ver}.jar")
        if not os.path.isfile(jpath) or not os.path.isfile(jar_path):
            QMessageBox.warning(self, "错误", f"缺少 {ver}.json 或 {ver}.jar")
            return

        with open(jpath, "r", encoding="utf-8") as f:
            vjson = json.load(f)

        # Build classpath directly from existing local libraries WITHOUT hash/completion check
        libs_dir = os.path.join(self.mc_dir, "libraries")
        cp_entries = []
        missing = 0
        for lib in vjson.get("libraries", []):
            if not check_rules(lib.get("rules")):
                continue
            dl = lib.get("downloads", {})
            art = dl.get("artifact")
            if art and art.get("path"):
                p = os.path.join(libs_dir, art["path"].replace("/", os.sep))
                if os.path.isfile(p):
                    cp_entries.append(p)
                else:
                    missing += 1
            elif lib.get("name"):
                parts = lib["name"].split(":")
                if len(parts) >= 3:
                    g, a, v = parts[0].replace(".", os.sep), parts[1], parts[2]
                    p = os.path.join(libs_dir, g, a, v, f"{a}-{v}.jar")
                    if os.path.isfile(p):
                        cp_entries.append(p)

        cp_entries.append(jar_path)
        classpath = ";".join(cp_entries)

        natives_dir = os.path.join(vpath, f"{ver}-natives")
        if not os.path.isdir(natives_dir):
            natives_dir = os.path.join(vpath, "natives")
        os.makedirs(natives_dir, exist_ok=True)

        username = self.username_edit.text().strip() or "Steve"
        player_uuid = str(uuid.uuid3(uuid.NAMESPACE_DNS, f"OfflinePlayer:{username}")).replace("-", "")
        assets_dir = os.path.join(self.mc_dir, "assets")
        idx_info = vjson.get("assetIndex", {})
        asset_idx = idx_info.get("id", vjson.get("assets", "5"))
        idx_path = os.path.join(assets_dir, "indexes", f"{asset_idx}.json")
        # If the asset index file is missing or unreadable (e.g. Access Denied), use a readable fallback
        idx_ok = False
        try:
            with open(idx_path, "rb") as _f:
                _f.read(16)
            idx_ok = True
        except Exception:
            idx_ok = False
        if not idx_ok and idx_info.get("url"):
            fallback_id = f"{asset_idx}_fixed"
            fallback_path = os.path.join(assets_dir, "indexes", f"{fallback_id}.json")
            try:
                if not os.path.exists(fallback_path):
                    os.makedirs(os.path.dirname(fallback_path), exist_ok=True)
                    ir = requests.get(map_bmcl_url(idx_info["url"]), timeout=20)
                    ir.raise_for_status()
                    with open(fallback_path, "wb") as _f:
                        _f.write(ir.content)
                asset_idx = fallback_id
                self.append_log(f"资源索引 {idx_path} 不可读，已自动切换并修复为 {fallback_id}.json")
            except Exception as _e:
                self.append_log(f"自动修复资源索引失败: {_e}")
        mem_mb = self.mem_spin.value()

        vars_map = {
            "${auth_player_name}": username,
            "${version_name}": ver,
            "${game_directory}": vpath if os.path.isdir(os.path.join(vpath, "saves")) else self.mc_dir,
            "${assets_root}": assets_dir,
            "${assets_index_name}": asset_idx,
            "${auth_uuid}": player_uuid,
            "${auth_access_token}": "0",
            "${clientid}": "0",
            "${auth_xuid}": "0",
            "${user_type}": "legacy",
            "${version_type}": "MC 1.20.114 Redstone Templates",
            "${natives_directory}": natives_dir,
            "${launcher_name}": "MC120111Launcher",
            "${launcher_version}": "1.0",
            "${classpath}": classpath,
        }

        def subst(s):
            for k, v in vars_map.items():
                s = s.replace(k, v)
            return s

        req_major = vjson.get("javaVersion", {}).get("majorVersion", 8)
        java_exe = self.java_edit.text().strip() or find_java(req_major)
        actual_major = get_java_major_version(java_exe)
        if actual_major is None or actual_major < req_major:
            better_java = find_java(req_major)
            better_major = get_java_major_version(better_java)
            if better_major is not None and better_major >= req_major:
                self.append_log(
                    f"[Java] 当前 Java ({java_exe}, Java {actual_major or '未知'}) 低于版本要求的 Java {req_major}，已自动切换为: {better_java} (Java {better_major})"
                )
                java_exe = better_java
                actual_major = better_major
                self.java_edit.setText(better_java)
            else:
                QMessageBox.warning(
                    self,
                    "Java 版本不兼容",
                    f"版本 {ver} 需要 Java {req_major} 或更高版本，当前检测到: {java_exe} (Java {actual_major or '未知'})。\n请在“设置”中指定 Java {req_major}+ 路径。",
                )
                return

        cmd = [java_exe, f"-Xmx{mem_mb}m", "-Xms512m"]

        args_obj = vjson.get("arguments", {})
        if args_obj:
            for item in args_obj.get("jvm", []):
                if isinstance(item, str):
                    cmd.append(subst(item))
                elif isinstance(item, dict) and check_rules(item.get("rules")):
                    val = item.get("value")
                    if isinstance(val, list):
                        cmd.extend(subst(x) for x in val)
                    elif isinstance(val, str):
                        cmd.append(subst(val))
        else:
            cmd.extend([f"-Djava.library.path={natives_dir}", "-cp", classpath])

        cmd.append(vjson.get("mainClass", "net.minecraft.client.main.Main"))

        if args_obj:
            for item in args_obj.get("game", []):
                if isinstance(item, str):
                    cmd.append(subst(item))
        elif vjson.get("minecraftArguments"):
            for part in vjson["minecraftArguments"].split():
                cmd.append(subst(part))

        self.append_log(f"[启动] 使用 Java: {java_exe} (Java {actual_major})")
        self.append_log(f"[启动] 正在直接启动 {ver} (跳过补全校验, 缺失库: {missing})...")
        try:
            proc = subprocess.Popen(
                cmd,
                cwd=vars_map["${game_directory}"],
                stderr=subprocess.PIPE,
                text=True,
                encoding="utf-8",
                errors="replace",
            )
            self.append_log(f"[启动] 游戏进程已启动！玩家: {username}")

            def monitor_proc(p):
                err_lines = []
                if p.stderr:
                    for line in p.stderr:
                        line = line.rstrip()
                        if line:
                            err_lines.append(line)
                            if len(err_lines) > 25:
                                err_lines.pop(0)
                rc = p.wait()
                if rc != 0:
                    tail = "\n".join(err_lines[-10:])
                    self.signals.log.emit(f"[错误] 游戏进程异常退出 (exit={rc})" + (f":\n{tail}" if tail else ""))

            threading.Thread(target=monitor_proc, args=(proc,), daemon=True).start()
        except Exception as e:
            QMessageBox.critical(self, "启动失败", str(e))

    # --- Vanilla Downloader (PCL2 / BMCLAPI) ---
    def fetch_vanilla_versions(self):
        self.append_log("正在从 PCL2 源 (BMCLAPI) 获取版本列表...")
        def worker():
            try:
                r = requests.get(f"{BMCLAPI_ROOT}/mc/game/version_manifest_v2.json", timeout=20)
                r.raise_for_status()
                versions = r.json().get("versions", [])
                self.signals.versions_loaded.emit(versions)
            except Exception as e:
                self.signals.finished.emit(False, f"获取版本列表失败: {e}")
        threading.Thread(target=worker, daemon=True).start()

    def on_versions_loaded(self, versions):
        self.vanilla_manifest = versions
        self.filter_vanilla_table()
        self.append_log(f"已加载 {len(versions)} 个原版版本")

    def filter_vanilla_table(self):
        mode = self.vanilla_filter.currentIndex()
        kw = self.vanilla_search.text().strip().lower()
        filtered = []
        for v in self.vanilla_manifest:
            if mode == 0 and v.get("type") != "release":
                continue
            if mode == 1 and v.get("type") != "snapshot":
                continue
            if kw and kw not in v.get("id", "").lower():
                continue
            filtered.append(v)
        self.vanilla_table.setRowCount(len(filtered))
        for i, v in enumerate(filtered):
            self.vanilla_table.setItem(i, 0, QTableWidgetItem(v.get("id", "")))
            self.vanilla_table.setItem(i, 1, QTableWidgetItem(v.get("type", "")))
            self.vanilla_table.setItem(i, 2, QTableWidgetItem(v.get("releaseTime", "")[:10]))

    def download_selected_vanilla(self):
        row = self.vanilla_table.currentRow()
        if row < 0:
            QMessageBox.information(self, "提示", "请先选择一个版本")
            return
        vid = self.vanilla_table.item(row, 0).text()
        entry = next((v for v in self.vanilla_manifest if v["id"] == vid), None)
        if not entry:
            return

        def worker():
            try:
                self.signals.log.emit(f"开始下载原版 {vid} (BMCLAPI 源)...")
                ver_dir = os.path.join(self.mc_dir, "versions", vid)
                os.makedirs(ver_dir, exist_ok=True)

                r = requests.get(map_bmcl_url(entry["url"]), timeout=25)
                r.raise_for_status()
                vjson = r.json()
                with open(os.path.join(ver_dir, f"{vid}.json"), "w", encoding="utf-8") as f:
                    json.dump(vjson, f, indent=2)

                tasks = []
                client_url = map_bmcl_url(vjson["downloads"]["client"]["url"])
                tasks.append((client_url, os.path.join(ver_dir, f"{vid}.jar")))

                libs_dir = os.path.join(self.mc_dir, "libraries")
                for lib in vjson.get("libraries", []):
                    if not check_rules(lib.get("rules")):
                        continue
                    art = lib.get("downloads", {}).get("artifact")
                    if art and art.get("url") and art.get("path"):
                        dst = os.path.join(libs_dir, art["path"].replace("/", os.sep))
                        if not os.path.exists(dst):
                            tasks.append((map_bmcl_url(art["url"]), dst))

                # Asset index
                idx_info = vjson.get("assetIndex", {})
                if idx_info.get("url"):
                    idx_dir = os.path.join(self.mc_dir, "assets", "indexes")
                    os.makedirs(idx_dir, exist_ok=True)
                    idx_path = os.path.join(idx_dir, f"{idx_info['id']}.json")
                    ir = requests.get(map_bmcl_url(idx_info["url"]), timeout=25)
                    ir.raise_for_status()
                    with open(idx_path, "wb") as f:
                        f.write(ir.content)
                    objs = ir.json().get("objects", {})
                    for obj in objs.values():
                        h = obj["hash"]
                        dst = os.path.join(self.mc_dir, "assets", "objects", h[:2], h)
                        if not os.path.exists(dst):
                            tasks.append((f"{BMCLAPI_ROOT}/assets/{h[:2]}/{h}", dst))

                total = len(tasks)
                done = 0
                self.signals.progress.emit(0, total, f"正在下载 {vid}")

                def dl_one(pair):
                    u, p = pair
                    os.makedirs(os.path.dirname(p), exist_ok=True)
                    resp = requests.get(u, timeout=30)
                    resp.raise_for_status()
                    with open(p, "wb") as f:
                        f.write(resp.content)

                with ThreadPoolExecutor(max_workers=12) as ex:
                    futs = [ex.submit(dl_one, t) for t in tasks]
                    for fut in as_completed(futs):
                        fut.result()
                        done += 1
                        if done % 10 == 0 or done == total:
                            self.signals.progress.emit(done, total, f"正在下载 {vid}")

                self.signals.finished.emit(True, f"原版 {vid} 下载完成！")
            except Exception as e:
                self.signals.finished.emit(False, f"下载失败: {e}")

        threading.Thread(target=worker, daemon=True).start()

    # --- Modrinth & CurseForge Resource Downloader ---
    def search_resources(self):
        src_idx = self.res_source.currentIndex()
        type_idx = self.res_type.currentIndex()
        mc_ver = self.res_ver.text().strip()
        query = self.res_query.text().strip()

        def worker():
            try:
                results = []
                if src_idx == 0:
                    # Modrinth
                    pt_map = ["resourcepack", "shader", "modpack", "mod"]
                    ptype = pt_map[type_idx]
                    facets = [[f"project_type:{ptype}"]]
                    if mc_ver:
                        facets.append([f"versions:{mc_ver}"])
                    params = {"query": query, "limit": 25, "facets": json.dumps(facets)}
                    try:
                        r = requests.get(f"{MCIM_MODRINTH}/search", params=params, timeout=15)
                        r.raise_for_status()
                    except Exception:
                        r = requests.get(f"{OFFICIAL_MODRINTH}/search", params=params, timeout=15)
                        r.raise_for_status()
                    for hit in r.json().get("hits", []):
                        results.append({
                            "source": "modrinth",
                            "id": hit["project_id"],
                            "title": hit["title"],
                            "author": hit.get("author", ""),
                            "downloads": hit.get("downloads", 0),
                            "desc": hit.get("description", ""),
                            "type": ptype,
                            "mc_ver": mc_ver,
                        })
                else:
                    # CurseForge via MCIM
                    cf_class_map = [12, 6552, 4471, 6]  # resourcepacks, shaders, modpacks, mods
                    params = {
                        "gameId": 432,
                        "classId": cf_class_map[type_idx],
                        "searchFilter": query,
                        "pageSize": 25,
                    }
                    if mc_ver:
                        params["gameVersion"] = mc_ver
                    r = requests.get(f"{MCIM_CURSEFORGE}/mods/search", params=params, timeout=15)
                    r.raise_for_status()
                    for hit in r.json().get("data", []):
                        authors = ", ".join(a.get("name", "") for a in hit.get("authors", []))
                        results.append({
                            "source": "curseforge",
                            "id": hit["id"],
                            "title": hit["name"],
                            "author": authors,
                            "downloads": hit.get("downloadCount", 0),
                            "desc": hit.get("summary", ""),
                            "type_idx": type_idx,
                            "latestFiles": hit.get("latestFiles", []),
                        })
                self.signals.search_results.emit(results, "ok")
            except Exception as e:
                self.signals.finished.emit(False, f"搜索失败: {e}")

        self.append_log(f"正在搜索资源: {query or '(热门)'}...")
        threading.Thread(target=worker, daemon=True).start()

    def on_search_results(self, results, _):
        self.current_results = results
        self.res_table.setRowCount(len(results))
        for i, item in enumerate(results):
            self.res_table.setItem(i, 0, QTableWidgetItem(item["title"]))
            self.res_table.setItem(i, 1, QTableWidgetItem(item["author"]))
            self.res_table.setItem(i, 2, QTableWidgetItem(f"{item['downloads']:,}"))
            self.res_table.setItem(i, 3, QTableWidgetItem(item["desc"]))
        self.append_log(f"搜索完成，共 {len(results)} 条结果")

    def download_selected_resource(self):
        row = self.res_table.currentRow()
        if row < 0 or row >= len(self.current_results):
            QMessageBox.information(self, "提示", "请先选择一个资源")
            return
        item = self.current_results[row]
        type_idx = self.res_type.currentIndex()
        folder_map = {
            0: os.path.join(self.mc_dir, "resourcepacks"),
            1: os.path.join(self.mc_dir, "shaderpacks"),
            2: os.path.join(self.mc_dir, "downloads", "modpacks"),
            3: os.path.join(self.mc_dir, "mods"),
        }
        target_dir = folder_map[type_idx]
        os.makedirs(target_dir, exist_ok=True)

        def worker():
            try:
                dl_url, fname = None, None
                if item["source"] == "modrinth":
                    params = {}
                    if item.get("mc_ver"):
                        params["game_versions"] = json.dumps([item["mc_ver"]])
                    try:
                        r = requests.get(f"{MCIM_MODRINTH}/project/{item['id']}/version", params=params, timeout=15)
                        r.raise_for_status()
                    except Exception:
                        r = requests.get(f"{OFFICIAL_MODRINTH}/project/{item['id']}/version", params=params, timeout=15)
                        r.raise_for_status()
                    vers = r.json()
                    if not vers:
                        raise RuntimeError("未找到匹配当前版本的下载文件")
                    f0 = vers[0]["files"][0]
                    dl_url, fname = f0["url"], f0["filename"]
                else:
                    files = item.get("latestFiles", [])
                    if not files:
                        r = requests.get(f"{MCIM_CURSEFORGE}/mods/{item['id']}/files", timeout=15)
                        r.raise_for_status()
                        files = r.json().get("data", [])
                    if not files:
                        raise RuntimeError("CurseForge 未返回可下载文件")
                    f0 = files[0]
                    dl_url = f0.get("downloadUrl")
                    fname = f0.get("fileName") or f"{item['id']}.zip"
                    if not dl_url:
                        fid = str(f0["id"])
                        dl_url = f"https://mod.mcimirror.top/curseforge/files/{fid[:4]}/{fid[4:]}/{fname}"

                self.signals.progress.emit(0, 100, f"下载 {fname}")
                resp = requests.get(dl_url, stream=True, timeout=60)
                resp.raise_for_status()
                total = int(resp.headers.get("content-length", 0))
                out_path = os.path.join(target_dir, fname)
                cur = 0
                with open(out_path, "wb") as f:
                    for chunk in resp.iter_content(chunk_size=65536):
                        if chunk:
                            f.write(chunk)
                            cur += len(chunk)
                            if total > 0:
                                self.signals.progress.emit(int(cur * 100 / total), 100, f"下载 {fname}")
                self.signals.finished.emit(True, f"已下载到: {out_path}")
            except Exception as e:
                self.signals.finished.emit(False, f"资源下载失败: {e}")

        threading.Thread(target=worker, daemon=True).start()


if __name__ == "__main__":
    app = QApplication(sys.argv)
    app.setStyleSheet(DARK_STYLESHEET)
    win = LauncherWindow()
    win.show()
    sys.exit(app.exec_())

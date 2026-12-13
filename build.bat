@echo off
set WORK=C:\chenjingshuo01\myworldccs\.minecraft\1.20.114_source
set JDK=C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot\bin
set LIB=C:\chenjingshuo01\myworldccs\.minecraft\libraries
set JAR=C:\chenjingshuo01\myworldccs\.minecraft\versions\1.20.114红石模板更新\1.20.114红石模板更新.jar
set CP=%JAR%
for %%J in (
  com\mojang\brigadier\1.1.8\brigadier-1.1.8.jar
  com\mojang\datafixerupper\6.0.8\datafixerupper-6.0.8.jar
  com\mojang\logging\1.1.1\logging-1.1.1.jar
  com\mojang\authlib\4.0.43\authlib-4.0.43.jar
  com\mojang\blocklist\1.0.10\blocklist-1.0.10.jar
  com\mojang\patchy\2.2.10\patchy-2.2.10.jar
  com\google\guava\guava\31.1-jre\guava-31.1-jre.jar
  com\google\guava\failureaccess\1.0.1\failureaccess-1.0.1.jar
  com\google\code\gson\gson\2.10\gson-2.10.jar
  it\unimi\dsi\fastutil\8.5.9\fastutil-8.5.9.jar
  org\slf4j\slf4j-api\2.0.1\slf4j-api-2.0.1.jar
  org\apache\logging\log4j\log4j-api\2.19.0\log4j-api-2.19.0.jar
  org\apache\logging\log4j\log4j-core\2.19.0\log4j-core-2.19.0.jar
  org\joml\joml\1.10.5\joml-1.10.5.jar
  org\lwjgl\lwjgl\3.3.1\lwjgl-3.3.1.jar
  org\lwjgl\lwjgl-glfw\3.3.1\lwjgl-glfw-3.3.1.jar
  org\lwjgl\lwjgl-opengl\3.3.1\lwjgl-opengl-3.3.1.jar
  org\lwjgl\lwjgl-stb\3.3.1\lwjgl-stb-3.3.1.jar
  org\lwjgl\lwjgl-openal\3.3.1\lwjgl-openal-3.3.1.jar
  org\lwjgl\lwjgl-jemalloc\3.3.1\lwjgl-jemalloc-3.3.1.jar
  org\lwjgl\lwjgl-tinyfd\3.3.1\lwjgl-tinyfd-3.3.1.jar
  net\java\dev\jna\jna\5.12.1\jna-5.12.1.jar
  org\apache\commons\commons-lang3\3.12.0\commons-lang3-3.12.0.jar
  commons-io\commons-io\2.11.0\commons-io-2.11.0.jar
  com\ibm\icu\icu4j\71.1\icu4j-71.1.jar
  com\github\oshi\oshi-core\6.2.2\oshi-core-6.2.2.jar
  org\apache\logging\log4j\log4j-slf4j2-impl\2.19.0\log4j-slf4j2-impl-2.19.0.jar
  io\netty\netty-buffer\4.1.82.Final\netty-buffer-4.1.82.Final.jar
) do call set CP=%%CP%%;%%LIB%%\%%J
if not exist "%WORK%\out" mkdir "%WORK%\out"
"%JDK%\javac.exe" -encoding UTF-8 -nowarn --release 17 -cp "%CP%" -d "%WORK%\out" "%WORK%\src\RedstoneTemplates.java" "%WORK%\src\RedstoneTemplateItem.java" "%WORK%\src\RedstoneTemplateRegistry.java"
echo COMPILE_EXIT=%ERRORLEVEL%

@echo off
set "JAVA_HOME=E:\Tools\jdks\jdk1.8.0_251"
set "PATH=%JAVA_HOME%\bin;%PATH%"

echo Building with JDK 8...
java -version

mvn clean package install

echo.
echo Build complete!
pause

@echo off
REM Run ECommerceApp with APM Agent
REM Make sure to build the agent first: cd ..\APMJavaAgent && mvn clean package

set AGENT_JAR=..\APMJavaAgent\target\APMJavaAgent-1.0-SNAPSHOT-shaded.jar
set LOG_FILE=C:/temp/apm.jsonl

if not exist %AGENT_JAR% (
    echo Error: APM Agent JAR not found at %AGENT_JAR%
    echo Please build the agent first: cd ..\APMJavaAgent && mvn clean package
    pause
    exit /b 1
)

echo Building test app...
call mvn clean compile -q

if errorlevel 1 (
    echo Build failed!
    pause
    exit /b 1
)

echo.
echo Starting ECommerceApp with APM Agent...
echo Log file: %LOG_FILE%
echo.
echo Monitor with: streamlit run ..\APMJavaAgent\dashboard\app.py -- --log %LOG_FILE%
echo.

java -javaagent:%AGENT_JAR%=minMs=10,maxDepth=15,sampling=1.0,debug=false,logFile=%LOG_FILE% ^
  -cp target/classes org.example.ECommerceApp

pause


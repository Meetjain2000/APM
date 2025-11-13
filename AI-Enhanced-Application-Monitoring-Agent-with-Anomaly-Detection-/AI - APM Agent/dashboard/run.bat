@echo off
REM Simple batch script to run the APM dashboard
REM Usage: run.bat [log_file_path]

if "%1"=="" (
    set APM_LOG=C:/temp/apm.jsonl
) else (
    set APM_LOG=%1
)

echo Starting APM Dashboard...
echo Log file: %APM_LOG%
echo.
streamlit run app.py -- --log %APM_LOG%


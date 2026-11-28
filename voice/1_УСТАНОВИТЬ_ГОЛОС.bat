@echo off
chcp 65001 >nul
echo Установка библиотек для голоса...
python -m pip install --upgrade pip
pip install -r requirements.txt
echo.
echo Готово! Теперь можно запускать 2_ЗАПУСТИТЬ_ГОЛОС.bat
pause

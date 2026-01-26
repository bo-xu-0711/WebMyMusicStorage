@echo off
echo Setting up environment variables for MyMusic Web Application...

REM 设置默认的Google OAuth2凭证（这些只是占位符，你需要用自己的真实凭证替换）
set GOOGLE_CLIENT_ID=563619077589-nll12nm8b8bl93454426r6nu5mvgut3d.apps.googleusercontent.com
set GOOGLE_CLIENT_SECRET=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
set SECURITY_REMEMBERME_KEY=uniqueAndSecureRememberMeKey123456789!

echo Starting MyMusic Web Application...
echo Using local profile for development...
echo.

REM 启动应用程序
call "C:\Users\Bob\Desktop\WebMyMusicStorage\apache-maven-3.9.6\bin\mvn.cmd" spring-boot:run -Plocal

echo.
echo Application stopped.
pause
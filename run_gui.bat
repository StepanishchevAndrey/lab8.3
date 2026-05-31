@echo off
cd /d C:\Users\avst1\Downloads\lab8.2
java --add-modules java.desktop -cp "target\classes;%USERPROFILE%\.m2\repository\org\openjfx\javafx-controls\17.0.6\javafx-controls-17.0.6-win.jar;%USERPROFILE%\.m2\repository\org\openjfx\javafx-fxml\17.0.6\javafx-fxml-17.0.6-win.jar;%USERPROFILE%\.m2\repository\org\openjfx\javafx-base\17.0.6\javafx-base-17.0.6-win.jar" com.p2p.Launcher
pause
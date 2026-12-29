#!/usr/bin/env bash
# Ajusta o projeto Android gerado pelo Capacitor: plugin nativo, tela ligada e permissões.
set -euo pipefail
PKG_DIR="android/app/src/main/java/br/com/coletoragnss/app"
mkdir -p "$PKG_DIR"
cp native/GnssTcpPlugin.java "$PKG_DIR/"
cp native/MainActivity.java "$PKG_DIR/"
cp native/GnssService.java "$PKG_DIR/"
cp native/CnbRinex.java "$PKG_DIR/"
cp native/CasterNtrip.java "$PKG_DIR/"
cp native/TrenaActivity.java "$PKG_DIR/"
cp native/TrenaGeo.java "$PKG_DIR/"

MANIFEST="android/app/src/main/AndroidManifest.xml"
for perm in CAMERA ACCESS_NETWORK_STATE ACCESS_WIFI_STATE CHANGE_NETWORK_STATE ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION VIBRATE WAKE_LOCK ACCESS_MOCK_LOCATION FOREGROUND_SERVICE FOREGROUND_SERVICE_CONNECTED_DEVICE POST_NOTIFICATIONS REQUEST_IGNORE_BATTERY_OPTIMIZATIONS REQUEST_INSTALL_PACKAGES; do
  if ! grep -q "android.permission.$perm" "$MANIFEST"; then
    sed -i "s#</manifest>#    <uses-permission android:name=\"android.permission.$perm\" />\n</manifest>#" "$MANIFEST"
  fi
done
# Bluetooth (Android 12+ usa CONNECT/SCAN; os antigos usam BLUETOOTH/ADMIN)
for linha in \
  '<uses-permission android:name="android.permission.BLUETOOTH" android:maxSdkVersion="30" />' \
  '<uses-permission android:name="android.permission.BLUETOOTH_ADMIN" android:maxSdkVersion="30" />' \
  '<uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />' \
  '<uses-permission android:name="android.permission.BLUETOOTH_SCAN" android:usesPermissionFlags="neverForLocation" />' \
  '<uses-feature android:name="android.hardware.bluetooth" android:required="false" />'; do
  nome=$(echo "$linha" | sed -E 's/.*android:name="([^"]+)".*/\1/')
  if ! grep -q "\"$nome\"" "$MANIFEST"; then
    sed -i "s#</manifest>#    $linha\n</manifest>#" "$MANIFEST"
  fi
done
# GPS do celular é opcional (o app funciona sem)
if ! grep -q "android.hardware.location.gps" "$MANIFEST"; then
  sed -i "s#</manifest>#    <uses-feature android:name=\"android.hardware.location.gps\" android:required=\"false\" />\n</manifest>#" "$MANIFEST"
fi
# trena pela câmera: opcional, o app instala e funciona igual em aparelho sem câmera ou sem realidade aumentada
if ! grep -q "TrenaActivity" "$MANIFEST"; then
  sed -i 's#</manifest>#    <uses-feature android:name="android.hardware.camera" android:required="false" />\n    <uses-feature android:name="android.hardware.camera.autofocus" android:required="false" />\n    <uses-feature android:name="android.hardware.camera.ar" android:required="false" />\n</manifest>#' "$MANIFEST"
  sed -i 's#</application>#    <meta-data android:name="com.google.ar.core" android:value="optional" />\n        <activity android:name=".TrenaActivity" android:exported="false" android:screenOrientation="portrait" android:configChanges="orientation|screenSize|keyboardHidden|uiMode" android:theme="@android:style/Theme.Black.NoTitleBar.Fullscreen" />\n    </application>#' "$MANIFEST"
fi
grep -q "com.google.ar:core" android/app/build.gradle || sed -i "s#^dependencies {#dependencies {\n    implementation 'com.google.ar:core:1.45.0'#" android/app/build.gradle
# serviço em primeiro plano (app continua ligado com a tela fechada ou tirado dos recentes)
if ! grep -q "GnssService" "$MANIFEST"; then
  sed -i 's#</application>#    <service android:name=".GnssService" android:exported="false" android:stopWithTask="false" android:foregroundServiceType="connectedDevice" />\n    </application>#' "$MANIFEST"
fi
# tráfego sem criptografia para casters NTRIP e receptor (HTTP simples)
sed -i 's#<application#<application android:usesCleartextTraffic="true"#' "$MANIFEST"

# versão visível no Android
if [ -n "${VERSION_CODE:-}" ]; then
  sed -i "s/versionCode [0-9]*/versionCode ${VERSION_CODE}/" android/app/build.gradle
  sed -i "s/versionName \"[^\"]*\"/versionName \"1.0.${VERSION_CODE}\"/" android/app/build.gradle
fi
# assinatura fixa: toda versão com a mesma chave, para instalar por cima sem desinstalar
if ! grep -q "wasurvey.keystore" android/app/build.gradle; then
cat >> android/app/build.gradle <<'GRADLE'

android {
    signingConfigs {
        debug {
            storeFile file('../../assinatura/wasurvey.keystore')
            storePassword 'android'
            keyAlias 'androiddebugkey'
            keyPassword 'android'
        }
    }
    buildTypes {
        debug { signingConfig signingConfigs.debug }
    }
}
GRADLE
fi
# nome e ícone do app (WA Survey)
RES="android/app/src/main/res"
sed -i 's#<string name="app_name">[^<]*</string>#<string name="app_name">WA Survey</string>#; s#<string name="title_activity_main">[^<]*</string>#<string name="title_activity_main">WA Survey</string>#' "$RES/values/strings.xml"
for d in mdpi hdpi xhdpi xxhdpi xxxhdpi; do
  cp resources/android/mipmap-$d/ic_launcher.png "$RES/mipmap-$d/ic_launcher.png"
  cp resources/android/mipmap-$d/ic_launcher_round.png "$RES/mipmap-$d/ic_launcher_round.png"
done
# tela de carregamento lisa, da mesma cor da abertura (no lugar da imagem padrão do Capacitor)
find "$RES" -name splash.png -exec cp resources/splash.png {} \;
rm -rf "$RES/mipmap-anydpi-v26"
echo "Projeto Android ajustado."

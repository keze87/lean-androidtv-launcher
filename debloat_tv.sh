#!/usr/bin/env bash
# ============================================================================
# Debloat del Carpincho para Google TV (onn. 4K Plus Streaming)
# ----------------------------------------------------------------------------
# Qué hace:
#   Desactiva mediante `adb shell pm disable-user --user 0` paquetes de
#   adware, telemetría y bloatware preinstalados, sin borrar nada del sistema
#   (100% reversible).
#
# Cómo usar:
#   ./debloat_tv.sh                     -> Desactiva los paquetes listados
#   ./debloat_tv.sh --revert            -> Vuelve a habilitar todos los paquetes
#   ./debloat_tv.sh -s 192.168.1.50:5555 -> Apunta a un dispositivo específico
# ============================================================================

set -euo pipefail

REVERT=false
SERIAL="${ANDROID_SERIAL:-}"

usage() {
	echo "Uso: $0 [--revert] [-s <serial_o_ip>] [-h|--help]"
}

while [[ $# -gt 0 ]]; do
	case "$1" in
	--revert)
		REVERT=true
		shift
		;;
	-s | --serial)
		if [[ -z "${2:-}" ]]; then
			echo "Ojo al piojo: -s requiere un serial o IP:puerto."
			exit 1
		fi
		SERIAL="$2"
		shift 2
		;;
	-h | --help)
		usage
		exit 0
		;;
	*)
		echo "Opción desconocida: $1"
		usage
		exit 1
		;;
	esac
done

if ! command -v adb >/dev/null 2>&1; then
	echo "Ojo al piojo: no se encontró 'adb' en el PATH."
	exit 1
fi

ADB=(adb)
if [[ -n "$SERIAL" ]]; then
	ADB+=(-s "$SERIAL")
fi

if ! state_err=$("${ADB[@]}" get-state 2>&1 >/dev/null); then
	echo "Ojo al piojo: no se pudo conectar al TV por ADB."
	echo "Detalle: $state_err"
	echo ""
	echo "Dispositivos detectados:"
	adb devices
	exit 1
fi

# Lista de paquetes seguros de desactivar (verificados en tu onn. 4K Plus)
PACKAGES=(
	# --- Adware, personalización de anuncios y telemetría ---
	"com.android.adservices.api"
	"com.android.ondevicepersonalization.services"
	"com.android.federatedcompute.services"
	# "com.android.sdksandbox" # genera bootloop
	"com.google.android.feedback"
	"com.android.tv.feedbackconsent"
	"com.google.android.partnersetup"

	# --- Bloatware de Google TV / Sistema ---
	"com.google.android.tungsten.setupwraith"
	"com.google.android.play.games"
	"com.google.android.marvin.talkback"
	"com.google.android.tts"
	"com.android.dreams.basic"

	# --- Restos de Android móvil innecesarios en un TV ---
	"com.android.healthconnect.controller"
	"com.android.health.connect.backuprestore"
	"com.android.printspooler"
	"com.android.providers.calendar"
	"com.google.android.syncadapters.calendar"
	"com.android.providers.contacts"
	"com.android.providers.userdictionary"
	"com.android.wallpaperbackup"
	"com.android.managedprovisioning"
	# "com.android.devicelockcontroller"
	"com.android.hotspot2.osulogin"

	# --- Notificaciones del fabricante (onn.) ---
	"com.onn.updatenotification"

	# --- OPCIONALES (descomentá lo que no uses) ---
	# YouTube stock (ya tenés SmartTube / TizenTube):
	# "com.google.android.youtube.tv"
	# "com.google.android.youtube.tvmusic"

	# Streaming preinstalado:
	# "com.netflix.ninja"
	# "com.netflix.tokenmanager"
	# "com.disney.disneyplus"

	# Google Assistant / búsqueda por voz (libera bastante RAM si no usás el mic):
	"com.google.android.katniss"

	# Protector de pantalla Ambient Mode de Google:
	# "com.google.android.apps.tv.dreamx"

	# Receptor de Chromecast:
	# "com.google.android.apps.mediashell"

	# Launcher stock de Google TV (descomentar solo con otro launcher fijado):
	"com.google.android.apps.tv.launcherx"
)

ok=0
skipped=0

for pkg in "${PACKAGES[@]}"; do
	if $REVERT; then
		printf "Habilitando %s... " "$pkg"
		output=$("${ADB[@]}" shell pm enable --user 0 "$pkg" 2>&1) || true
	else
		printf "Desactivando %s... " "$pkg"
		output=$("${ADB[@]}" shell pm disable-user --user 0 "$pkg" 2>&1) || true
	fi

	if [[ "$output" == *"new state:"* ]]; then
		echo "OK"
		ok=$((ok + 1))
	else
		echo "OMITIDO"
		echo "  -> ${output//$'\r'/}"
		skipped=$((skipped + 1))
	fi
done

echo ""
echo "Resumen: $ok procesados, $skipped omitidos/con error."
if $REVERT; then
	echo "Joyita, se rehabilitaron los paquetes."
else
	echo "Cortala de una: debloat terminado. Si querés revertir, corré: $0 --revert"
fi

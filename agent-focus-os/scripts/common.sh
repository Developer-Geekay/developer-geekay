# Sourced by the other scripts: tool names and paths that differ on Windows (Git Bash).
EXE='' BAT='' VENV_BIN=bin PYTHON=python3 WINDOWS=''
case "$(uname -s)" in
MINGW* | MSYS* | CYGWIN*)
    WINDOWS=1 EXE=.exe BAT=.bat VENV_BIN=Scripts PYTHON=python
    [ -z "${ANDROID_HOME:-}" ] || ANDROID_HOME="$(cygpath -u "$ANDROID_HOME")"
    ;;
esac

# Git Bash rewrites arguments such as /sdcard into Windows paths; device commands must not be touched.
# Local paths given to adb must therefore be relative.
adb() { MSYS_NO_PATHCONV=1 MSYS2_ARG_CONV_EXCL='*' "$ANDROID_HOME/platform-tools/adb$EXE" "$@"; }

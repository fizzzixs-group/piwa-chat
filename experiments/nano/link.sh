set -eu
L=/tmp/llama.cpp-b6000
if [ "${1:-}" = host ];then
 T=/tmp/cpu
 C=g++
 FLAGS="-o bench -pthread"
else
 T=/tmp/arm
 C=/tmp/android-ndk-r27c/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android26-clang++
 FLAGS="-shared -fPIC -static-libstdc++ -Wl,-z,max-page-size=16384 -Wl,--no-undefined -Wl,-s -o libpiwa.so -llog"
fi
$C -O2 -std=c++17 -I$L/include -I$L/ggml/include engine.cpp -Wl,--start-group $T/src/libllama.a $T/ggml/src/*.a -Wl,--end-group $FLAGS

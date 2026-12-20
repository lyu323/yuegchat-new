# YEC/1 多语言核心构建（1.0.38）：零第三方依赖
# Java/Rust 由 Android Gradle 与 rust/yuegchat-core 的既有流程构建，本文件管 C/C++/Python/Node.js
.PHONY: all lib cli cpp cross test clean

all: lib cli cpp cross

lib:
	gcc -O2 -Wall -Wextra -fPIC -shared -o c/libyec.so c/yec.c

cli: lib
	gcc -O2 -Wall -Wextra -Ic -o c/yec-cli c/yec_cli.c -Lc -lyec -Wl,-rpath,'$$ORIGIN'

cpp: lib
	g++ -std=c++17 -O2 -Wall -Wextra -Ic -o cpp/yec-cpp cpp/yec_demo.cpp -Lc -lyec -Wl,-rpath,'$$ORIGIN/../c'

cross: cli cpp
	python3 tests/cross_lang.py

test: all

clean:
	rm -f c/libyec.so c/yec-cli cpp/yec-cpp

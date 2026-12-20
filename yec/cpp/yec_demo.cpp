/* YEC/1 C++ 命令行与 RAII 演示： kat | seal <文本> | open <信封> | window */
#include "yec.hpp"
#include <ctime>
#include <iostream>

static yec::SealParams cross(const std::string &plain) {
    yec::SealParams p;
    p.secret = "YEC-CROSS-SECRET"; p.from = "ygA"; p.to = "ygB";
    p.purpose = "msg"; p.plain = plain.empty() ? "YEC 跨语言互通测试" : plain;
    p.epoch = 7; p.seq = 101; p.flags = 0;
    p.ts = (uint64_t)std::time(nullptr) * 1000ULL;
    for (int i=0;i<16;i++) p.salt.push_back((uint8_t)(i*7+1));
    for (int i=0;i<12;i++) p.iv.push_back((uint8_t)(i*3+5));
    return p;
}
static std::string up(std::string s) {
    for (char &c : s) if (c>='a'&&c<='f') c = (char)(c-'a'+'A');
    return s;
}
static std::string jsonStr(const std::string &s) { return "\"" + s + "\""; }

int main(int argc, char **argv) {
    try {
        std::string cmd = argc > 1 ? argv[1] : "";
        if (cmd == "kat") {
            std::vector<uint8_t> salt;
            for (int i=0;i<16;i++) salt.push_back((uint8_t)(i*7+1));
            auto d = yec::derive("YEC-KAT-IKM", salt, "msg", 0, "ygKATA|ygKATB");
            auto c0 = yec::initialChain("YEC-KAT-IKM", "ygKATA|ygKATB");
            auto c1 = yec::ratchetStep(c0);
            std::cout << "{\"lang\":\"cpp\",\"version\":\"" << YEC_VERSION
                      << "\",\"derive\":" << jsonStr(up(yec::hexLower(d)))
                      << ",\"chain0\":" << jsonStr(up(c0))
                      << ",\"chain1\":" << jsonStr(up(c1)) << "}\n";
        } else if (cmd == "seal") {
            std::cout << yec::seal(cross(argc > 2 ? argv[2] : "")) << "\n";
        } else if (cmd == "open") {
            if (argc < 3) return 1;
            yec::Open o = yec::open(argv[2], "YEC-CROSS-SECRET", "ygB", "ygA", "msg");
            std::cout << o.plain << "\n";
        } else if (cmd == "window") {
            yec::ReplayWindow w;
            bool ok = true;
            for (uint64_t s : {3003ULL,3001ULL,3002ULL}) ok &= w.accept("cpp-window",s) && w.commit("cpp-window",s);
            ok &= !w.accept("cpp-window",3001);
            ok &= !w.accept("cpp-window",2903);
            ok &= w.accept("cpp-window",3067);
            std::cout << "{\"lang\":\"cpp\",\"window\":" << (ok?"true":"false")
                      << ",\"sessions\":" << w.sessions() << "}\n";
            return ok ? 0 : 1;
        } else return 1;
    } catch (const yec::Error &e) {
        std::cerr << "YEC C++ 失败：" << e.what() << "\n";
        return 1;
    }
    return 0;
}

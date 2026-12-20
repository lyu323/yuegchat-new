/* YEC/1 · C++17 RAII 封装（1.0.38）
 * 仅包装 C ABI（yec.h），不重新实现协议逻辑：
 * std::string / std::vector / 异常 / 自定义 deleter，杜绝裸指针与缓冲区越界。
 */
#pragma once
#include "yec.h"

#include <cstdint>
#include <cstring>
#include <memory>
#include <stdexcept>
#include <string>
#include <vector>

namespace yec {

class Error : public std::runtime_error {
public: explicit Error(const std::string &s) : std::runtime_error(s) {}
};

struct Open {
    std::string plain;
    uint32_t epoch = 0, seq = 0;
    uint64_t ts = 0;
};

inline std::string hexLower(const std::vector<uint8_t> &b) {
    static const char *H = "0123456789abcdef";
    std::string s; s.reserve(b.size()*2);
    for (uint8_t x : b) { s += H[x>>4]; s += H[x&15]; }
    return s;
}

inline std::vector<uint8_t> derive(const std::string &ikm,
                                   const std::vector<uint8_t> &salt,
                                   const std::string &purpose,
                                   uint32_t epoch, const std::string &ctx) {
    std::vector<uint8_t> out(32);
    const uint8_t *sp = salt.empty() ? nullptr : salt.data();
    if (yec_derive(ikm.c_str(), sp, salt.size(), purpose.c_str(), epoch, ctx.c_str(), out.data()))
        throw Error("yec_derive 失败");
    return out;
}

inline std::string canonical(const std::string &a, const std::string &b) {
    char buf[512];
    if (yec_canonical(a.c_str(), b.c_str(), buf, sizeof(buf))) throw Error("canonical 缓冲不足");
    return buf;
}

inline std::string initialChain(const std::string &secret, const std::string &ctx) {
    char out[65];
    if (yec_initial_chain(secret.c_str(), ctx.c_str(), out)) throw Error("initial_chain 失败");
    return out;
}
inline std::string ratchetStep(const std::string &chain) {
    char out[65];
    if (yec_ratchet_step(chain.c_str(), out)) throw Error("ratchet_step 失败");
    return out;
}
inline std::string fingerprint(const std::string &pub) {
    char out[40];
    if (yec_fingerprint(pub.c_str(), out)) throw Error("fingerprint 失败");
    return out;
}
inline std::string sas(const std::string &shared) {
    char out[7];
    if (yec_sas(shared.c_str(), out)) return "------";
    return out;
}

struct SealParams {
    std::string secret, from, to, purpose, plain;
    uint32_t epoch = 0, seq = 0;
    uint8_t flags = 0;
    uint64_t ts = 0;
    std::vector<uint8_t> salt, iv;
};

inline std::string seal(const SealParams &p) {
    if (p.salt.size() != 16 || p.iv.size() != 12) throw Error("salt/iv 长度不符");
    std::vector<char> buf(p.plain.size()*3 + 1024);
    if (yec_seal(p.secret.c_str(), p.from.c_str(), p.to.c_str(), p.epoch, p.seq,
                 p.flags, p.purpose.c_str(), p.plain.c_str(), p.ts,
                 p.salt.data(), p.iv.data(), buf.data(), buf.size()))
        throw Error("yec_seal 失败");
    return buf.data();
}

inline Open open(const std::string &env, const std::string &secret,
                 const std::string &from, const std::string &to,
                 const std::string &purpose) {
    std::vector<char> buf(env.size() + 64);
    Open o;
    int n = yec_open(env.c_str(), secret.c_str(), from.c_str(), to.c_str(),
                     purpose.c_str(), buf.data(), buf.size(), &o.epoch, &o.seq, &o.ts);
    if (n < 0) throw Error("YEC open 拒绝（认证失败或超出时间窗）");
    o.plain.assign(buf.data(), (size_t)n);
    return o;
}

/** RAII 滑动窗口：认证通过才 commit，析构自动释放 C 侧资源 */
class ReplayWindow {
public:
    ReplayWindow() : w_(yec_replay_new(), &yec_replay_free) {
        if (!w_) throw Error("yec_replay_new 失败");
    }
    bool accept(const std::string &key, uint64_t seq) {
        return yec_replay_accept(w_.get(), key.c_str(), seq) != 0;
    }
    bool commit(const std::string &key, uint64_t seq) {
        return yec_replay_commit(w_.get(), key.c_str(), seq) != 0;
    }
    int sessions() const { return yec_replay_sessions(w_.get()); }
    ReplayWindow(const ReplayWindow&) = delete;
    ReplayWindow& operator=(const ReplayWindow&) = delete;
private:
    std::unique_ptr<void, decltype(&yec_replay_free)> w_;
};

} // namespace yec

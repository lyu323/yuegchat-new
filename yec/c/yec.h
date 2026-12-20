/* YEC/1 多语言核心 · C ABI（1.0.38）
 * 与 Java 的 YecCipher 完全同协议：YEC1 信封 / HKDF-SHA256 域分离 /
 * AES-256-GCM / 棘轮链 / 身份指纹 / SAS / 64 位滑动窗口防重放。
 * SHA-256 与 HMAC/HKDF 为纯 C 手写（零第三方依赖），
 * AES-256-GCM 调用 OpenSSL EVP（宿主工具与后端场景）。
 * 编译：gcc -O2 -fPIC -shared -o libyec.so yec.c -lcrypto
 */
#ifndef YEC_H
#define YEC_H

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

#define YEC_VERSION      "YEC/1.0.38"
#define YEC_PREFIX       "YEC1:"
#define YEC_DOMAIN       "YEC/1|"
#define YEC_HEAD_LEN     55   /* 51 头部 + 4 密文长度 */
#define YEC_AAD_HEAD     51
#define YEC_SALT_LEN     16
#define YEC_IV_LEN       12
#define YEC_TAG_LEN      16
#define YEC_REPLAY_WIDTH 64

/* 原语 */
int  yec_gcm_seal(const uint8_t key[32], const uint8_t iv[12],
                  const uint8_t *aad, size_t alen, const uint8_t *pt, size_t plen,
                  uint8_t *ct, size_t *clen);
int  yec_gcm_open(const uint8_t key[32], const uint8_t iv[12],
                  const uint8_t *aad, size_t alen, const uint8_t *ct, size_t clen,
                  uint8_t *pt, size_t *plen);
int  yec_sha256(const uint8_t *data, size_t len, uint8_t out[32]);
int  yec_hmac_sha256(const uint8_t *key, size_t klen,
                     const uint8_t *msg, size_t mlen, uint8_t out[32]);
/* HKDF-SHA256：PRK=HMAC(salt,ikm)，OKM=HMAC(PRK, info||0x01)，info="YEC/1|purpose|epoch|ctx" */
int  yec_derive(const char *ikm, const uint8_t *salt, size_t slen,
                const char *purpose, uint32_t epoch, const char *ctx, uint8_t out[32]);
int  yec_canonical(const char *a, const char *b, char *out, size_t cap);
int  yec_initial_chain(const char *secret, const char *ctx, char out[65]);
int  yec_ratchet_step(const char *chain_hex, char out[65]);
int  yec_fingerprint(const char *pub_hex, char out[40]);
int  yec_sas(const char *shared, char out[7]);

/* 版本化信封：ts 毫秒；salt/iv 由调用方传入便于确定性测试；out 需 >= 4+ 2*(55+明文+16) */
int  yec_seal(const char *secret, const char *from, const char *to,
              uint32_t epoch, uint32_t seq, uint8_t flags, const char *purpose,
              const char *plain, uint64_t ts,
              const uint8_t salt[16], const uint8_t iv[12],
              char *out, size_t cap);
/* 解封：plain_out 需 >= 密文长度+1；校验时间窗 ±300s 后才写入；认证失败一律返回 <0 */
int  yec_open(const char *raw, const char *secret, const char *from, const char *to,
              const char *purpose, char *plain_out, size_t cap,
              uint32_t *epoch, uint32_t *seq, uint64_t *ts);

/* 64 位滑动窗口防重放（认证通过才 commit） */
void *yec_replay_new(void);
void  yec_replay_free(void *w);
int   yec_replay_accept(void *w, const char *key, uint64_t seq);
int   yec_replay_commit(void *w, const char *key, uint64_t seq);
int   yec_replay_sessions(void *w);

/* 常量：与 Java Yec.java 的 KAT_* 一致 */
extern const char *YEC_KAT_DERIVE;
extern const char *YEC_KAT_CHAIN0;
extern const char *YEC_KAT_CHAIN1;

#ifdef __cplusplus
}
#endif
#endif /* YEC_H */

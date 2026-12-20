/* YEC/1 C 命令行： kat | seal <文本> | open <信封> | window */
#include "yec.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>

static const char *CROSS_SECRET = "YEC-CROSS-SECRET";
static const char *CROSS_FROM   = "ygA";
static const char *CROSS_TO     = "ygB";
static const char *CROSS_PURPOSE= "msg";
static const char *CROSS_PLAIN  = "YEC 跨语言互通测试";

static void cross_salt(uint8_t s[16]) { for (int i=0;i<16;i++) s[i]=(uint8_t)(i*7+1); }
static void cross_iv(uint8_t v[12])  { for (int i=0;i<12;i++) v[i]=(uint8_t)(i*3+5); }

static void hex_lower_local(const uint8_t *b, char *out) {
    static const char *H = "0123456789abcdef";
    for (int i=0;i<32;i++) { out[2*i]=H[b[i]>>4]; out[2*i+1]=H[b[i]&15]; }
    out[64] = 0;
}
static int cmd_kat(void) {
    uint8_t salt[16]; cross_salt(salt);
    uint8_t d[32]; char c0[65], c1[65];
    if (yec_derive("YEC-KAT-IKM", salt, 16, "msg", 0, "ygKATA|ygKATB", d)) return 1;
    char dl[65]; hex_lower_local(d, dl);
    if (yec_initial_chain("YEC-KAT-IKM", "ygKATA|ygKATB", c0)) return 1;
    if (yec_ratchet_step(c0, c1)) return 1;
    printf("{\"lang\":\"c\",\"version\":\"%s\",\"derive\":\"%s\",\"chain0\":\"%s\",\"chain1\":\"%s\"}\n",
           YEC_VERSION, dl, c0, c1);
    return 0;
}

static int cmd_seal(const char *plain) {
    if (!plain || !*plain) plain = CROSS_PLAIN;
    uint8_t salt[16], iv[12]; cross_salt(salt); cross_iv(iv);
    uint64_t ts = (uint64_t)time(NULL)*1000ULL;
    char out[8192];
    if (yec_seal(CROSS_SECRET, CROSS_FROM, CROSS_TO, 7, 101, 0,
                 CROSS_PURPOSE, plain, ts, salt, iv, out, sizeof(out))) return 1;
    printf("%s\n", out);
    return 0;
}
static int cmd_open(const char *env) {
    char plain[8192]; uint32_t ep, sq; uint64_t ts;
    int n = yec_open(env, CROSS_SECRET, CROSS_TO, CROSS_FROM, CROSS_PURPOSE,
                     plain, sizeof(plain), &ep, &sq, &ts);
    if (n < 0) { fprintf(stderr, "YEC open 拒绝\n"); return 1; }
    printf("%s\n", plain);
    return 0;
}
static int cmd_window(void) {
    void *w = yec_replay_new();
    int ok = 1;
    /* 乱序到达：3,1,2 都应接受；窗口内重放 1 应拒绝；滑出窗口 old 应拒绝 */
    uint64_t seqs[] = {3003,3001,3002};
    for (int i=0;i<3;i++) { if (!yec_replay_accept(w,"c-window",seqs[i]) || !yec_replay_commit(w,"c-window",seqs[i])) ok=0; }
    if (yec_replay_accept(w,"c-window",3001)) ok=0;              /* 重放 */
    if (yec_replay_accept(w,"c-window",3003-100)) ok=0;          /* 滑出 64 位窗口 */
    if (!yec_replay_accept(w,"c-window",3003+64)) ok=0;
    printf("{\"lang\":\"c\",\"window\":%s,\"sessions\":%d}\n", ok?"true":"false", yec_replay_sessions(w));
    yec_replay_free(w);
    return ok ? 0 : 1;
}

int main(int argc, char **argv) {
    if (argc < 2) return 1;
    if (!strcmp(argv[1],"kat")) return cmd_kat();
    if (!strcmp(argv[1],"seal")) return cmd_seal(argc > 2 ? argv[2] : NULL);
    if (!strcmp(argv[1],"open")) return argc > 2 ? cmd_open(argv[2]) : 1;
    if (!strcmp(argv[1],"window")) return cmd_window();
    return 1;
}

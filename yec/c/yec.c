/* YEC/1 多语言核心 · C 实现（1.0.38） */
#include "yec.h"

#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>

const char *YEC_KAT_DERIVE = "8485085096DCD62BD9CA32A4D402EA62D1CB40505E62FBB0C80EA345B8B9B5CF";
const char *YEC_KAT_CHAIN0 = "5E87FB52DBC9EBF9F818FF2AF739534F1EDAF35582090C7EC901F8FDE6F810E5";
const char *YEC_KAT_CHAIN1 = "5D83D1F16C4FA5EAAD39E30D9ED4249EAF9CCB897D6311B32C77CD55731BF6E2";

static const uint32_t K[64] = {
0x428a2f98,0x71374491,0xb5c0fbcf,0xe9b5dba5,0x3956c25b,0x59f111f1,0x923f82a4,0xab1c5ed5,
0xd807aa98,0x12835b01,0x243185be,0x550c7dc3,0x72be5d74,0x80deb1fe,0x9bdc06a7,0xc19bf174,
0xe49b69c1,0xefbe4786,0x0fc19dc6,0x240ca1cc,0x2de92c6f,0x4a7484aa,0x5cb0a9dc,0x76f988da,
0x983e5152,0xa831c66d,0xb00327c8,0xbf597fc7,0xc6e00bf3,0xd5a79147,0x06ca6351,0x14292967,
0x27b70a85,0x2e1b2138,0x4d2c6dfc,0x53380d13,0x650a7354,0x766a0abb,0x81c2c92e,0x92722c85,
0xa2bfe8a1,0xa81a664b,0xc24b8b70,0xc76c51a3,0xd192e819,0xd6990624,0xf40e3585,0x106aa070,
0x19a4c116,0x1e376c08,0x2748774c,0x34b0bcb5,0x391c0cb3,0x4ed8aa4a,0x5b9cca4f,0x682e6ff3,
0x748f82ee,0x78a5636f,0x84c87814,0x8cc70208,0x90befffa,0xa4506ceb,0xbef9a3f7,0xc67178f2};

#define ROR(x,n) (((x) >> (n)) | ((x) << (32-(n))))

int yec_sha256(const uint8_t *data, size_t len, uint8_t out[32]) {
    if (!data && len) return -1;
    uint32_t h[8] = {0x6a09e667,0xbb67ae85,0x3c6ef372,0xa54ff53a,
                     0x510e527f,0x9b05688c,0x1f83d9ab,0x5be0cd19};
    uint64_t bitlen = (uint64_t)len * 8;
    size_t total = len + 1;
    while (total % 64 != 56) total++;
    total += 8;
    uint8_t *msg = (uint8_t*)calloc(total, 1);
    if (!msg) return -1;
    if (len) memcpy(msg, data, len);
    msg[len] = 0x80;
    for (int i = 0; i < 8; i++) msg[total-8+i] = (uint8_t)(bitlen >> (56-8*i));
    for (size_t off = 0; off < total; off += 64) {
        uint32_t w[64];
        for (int i = 0; i < 16; i++) {
            const uint8_t *p = msg + off + i*4;
            w[i] = ((uint32_t)p[0]<<24)|((uint32_t)p[1]<<16)|((uint32_t)p[2]<<8)|p[3];
        }
        for (int i = 16; i < 64; i++) {
            uint32_t s0 = ROR(w[i-15],7)^ROR(w[i-15],18)^(w[i-15]>>3);
            uint32_t s1 = ROR(w[i-2],17)^ROR(w[i-2],19)^(w[i-2]>>10);
            w[i] = w[i-16]+s0+w[i-7]+s1;
        }
        uint32_t a=h[0],b=h[1],c=h[2],d=h[3],e=h[4],f=h[5],g=h[6],hh=h[7];
        for (int i = 0; i < 64; i++) {
            uint32_t S1=ROR(e,6)^ROR(e,11)^ROR(e,25);
            uint32_t ch=(e&f)^((~e)&g);
            uint32_t t1=hh+S1+ch+K[i]+w[i];
            uint32_t S0=ROR(a,2)^ROR(a,13)^ROR(a,22);
            uint32_t maj=(a&b)^(a&c)^(b&c);
            uint32_t t2=S0+maj;
            hh=g;g=f;f=e;e=d+t1;d=c;c=b;b=a;a=t1+t2;
        }
        h[0]+=a;h[1]+=b;h[2]+=c;h[3]+=d;h[4]+=e;h[5]+=f;h[6]+=g;h[7]+=hh;
    }
    for (int i = 0; i < 8; i++) {
        out[i*4]=(uint8_t)(h[i]>>24); out[i*4+1]=(uint8_t)(h[i]>>16);
        out[i*4+2]=(uint8_t)(h[i]>>8); out[i*4+3]=(uint8_t)h[i];
    }
    free(msg);
    return 0;
}

int yec_hmac_sha256(const uint8_t *key, size_t klen,
                    const uint8_t *msg, size_t mlen, uint8_t out[32]) {
    uint8_t k[64]; memset(k, 0, sizeof(k));
    if (klen > 64) { if (yec_sha256(key, klen, k)) return -1; }
    else if (klen) memcpy(k, key, klen);
    uint8_t inner[64 + 4096], outer[64 + 32];
    size_t ilen = 64 + mlen;
    if (ilen > sizeof(inner)) return -1;
    for (int i = 0; i < 64; i++) inner[i] = k[i] ^ 0x36;
    if (mlen) memcpy(inner+64, msg, mlen);
    uint8_t ih[32];
    if (yec_sha256(inner, ilen, ih)) return -1;
    for (int i = 0; i < 64; i++) outer[i] = k[i] ^ 0x5c;
    memcpy(outer+64, ih, 32);
    return yec_sha256(outer, 96, out);
}

static void hex_lower(const uint8_t *b, size_t n, char *out) {
    static const char *H = "0123456789abcdef";
    for (size_t i = 0; i < n; i++) { out[2*i]=H[b[i]>>4]; out[2*i+1]=H[b[i]&15]; }
    out[2*n] = 0;
}
static void hex_upper(const uint8_t *b, size_t n, char *out) {
    static const char *H = "0123456789ABCDEF";
    for (size_t i = 0; i < n; i++) { out[2*i]=H[b[i]>>4]; out[2*i+1]=H[b[i]&15]; }
    out[2*n] = 0;
}
static int hexval(char c) {
    if (c>='0'&&c<='9') return c-'0';
    if (c>='a'&&c<='f') return c-'a'+10;
    if (c>='A'&&c<='F') return c-'A'+10;
    return -1;
}
static size_t unhex(const char *s, uint8_t *out, size_t cap) {
    size_t i = 0, n = 0;
    while (s[2*i] && s[2*i+1] && n < cap) {
        int a = hexval(s[2*i]), b = hexval(s[2*i+1]);
        if (a < 0 || b < 0) break;
        out[n++] = (uint8_t)((a<<4)|b); i++;
    }
    return n;
}

int yec_derive(const char *ikm, const uint8_t *salt, size_t slen,
               const char *purpose, uint32_t epoch, const char *ctx, uint8_t out[32]) {
    if (!ikm || !purpose || !ctx) return -1;
    const uint8_t *s = slen ? salt : NULL;
    uint8_t prk[32];
    if (yec_hmac_sha256(s, slen, (const uint8_t*)ikm, strlen(ikm), prk)) return -1;
    char info[512];
    int n = snprintf(info, sizeof(info), "%s%s|%u|%s", YEC_DOMAIN, purpose, epoch, ctx);
    if (n < 0 || (size_t)n >= sizeof(info)-1) return -1;
    uint8_t msg[513];
    memcpy(msg, info, (size_t)n); msg[n] = 1;
    return yec_hmac_sha256(prk, 32, msg, (size_t)n+1, out);
}

int yec_canonical(const char *a, const char *b, char *out, size_t cap) {
    if (!a) a = "";
    if (!b) b = "";
    const char *x = a, *y = b;
    if (strcmp(x, y) > 0) { x = b; y = a; }
    int n = snprintf(out, cap, "%s|%s", x, y);
    return n >= 0 && (size_t)n < cap ? 0 : -1;
}

/* epoch 代密钥：hex(derive(root,"YEC/1|epoch","ratchet",epoch,ctx))，与 Java epochSecret 一致 */
static int epoch_secret(const char *root, uint32_t epoch, const char *ctx, char out[65]) {
    uint8_t d[32];
    static const uint8_t es[] = {'Y','E','C','/','1','|','e','p','o','c','h'};
    if (yec_derive(root, es, sizeof(es), "ratchet", epoch, ctx, d)) return -1;
    hex_lower(d, 32, out);
    return 0;
}

int yec_initial_chain(const char *secret, const char *ctx, char out[65]) {
    uint8_t d[32];
    static const uint8_t c0[] = {'Y','E','C','/','1','|','c','h','a','i','n','0'};
    if (yec_derive(secret, c0, sizeof(c0), "ratchet", 0, ctx, d)) return -1;
    hex_lower(d, 32, out);
    return 0;
}

int yec_ratchet_step(const char *chain_hex, char out[65]) {
    if (!chain_hex || strlen(chain_hex) < 64) return -1;
    uint8_t ck[32], d[32];
    if (unhex(chain_hex, ck, 32) != 32) return -1;
    static const uint8_t label[] = {'Y','E','C','/','1','|','r','a','t','c','h','e','t'};
    if (yec_hmac_sha256(ck, 32, label, sizeof(label), d)) return -1;
    hex_lower(d, 32, out);
    return 0;
}

int yec_fingerprint(const char *pub_hex, char out[40]) {
    if (!pub_hex || !*pub_hex) return -1;
    uint8_t h[32];
    if (yec_sha256((const uint8_t*)pub_hex, strlen(pub_hex), h)) return -1;
    char up[33]; hex_upper(h, 16, up); up[32] = 0;
    int p = 0;
    for (int i = 0; i < 32; i += 4) {
        if (i) out[p++] = '-';
        memcpy(out+p, up+i, 4); p += 4;
    }
    out[p] = 0;
    return 0;
}

int yec_sas(const char *shared, char out[7]) {
    if (!shared || !*shared) { memcpy(out, "------", 7); return -1; }
    uint8_t h[32];
    if (yec_sha256((const uint8_t*)shared, strlen(shared), h)) return -1;
    int64_t v = ((int64_t)(h[0]&0xFF)<<24)|((int64_t)(h[1]&0xFF)<<16)
              |((int64_t)(h[2]&0xFF)<<8)|(int64_t)(h[3]&0xFF);
    int64_t m = v % 1000000LL; if (m < 0) m = -m;
    snprintf(out, 7, "%06lld", (long long)m);
    return 0;
}

/* ---- Base64 URL-safe 无填充 ---- */
static const char *B64 = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";
static size_t b64_encode2(const uint8_t *in, size_t n, char *out, size_t cap) {
    size_t p = 0;
    size_t i = 0;
    while (i + 3 <= n) {
        uint32_t v = ((uint32_t)in[i]<<16)|((uint32_t)in[i+1]<<8)|in[i+2];
        if (p+4 >= cap) return 0;
        out[p++]=B64[(v>>18)&63]; out[p++]=B64[(v>>12)&63];
        out[p++]=B64[(v>>6)&63];  out[p++]=B64[v&63];
        i += 3;
    }
    if (i < n) {
        uint32_t v = (uint32_t)in[i] << 16;
        if (i+1 < n) v |= (uint32_t)in[i+1] << 8;
        if (p+3 >= cap) return 0;
        out[p++]=B64[(v>>18)&63]; out[p++]=B64[(v>>12)&63];
        if (i+1 < n) out[p++]=B64[(v>>6)&63];
    }
    out[p] = 0;
    return p;
}
static int b64val(char c) {
    if (c>='A'&&c<='Z') return c-'A';
    if (c>='a'&&c<='z') return c-'a'+26;
    if (c>='0'&&c<='9') return c-'0'+52;
    if (c=='-') return 62;
    if (c=='_') return 63;
    return -1;
}
static size_t b64_decode(const char *s, uint8_t *out, size_t cap) {
    size_t p = 0; int acc = 0, bits = 0;
    for (const char *q = s; *q; q++) {
        int v = b64val(*q); if (v < 0) return 0;
        acc = (acc<<6)|v; bits += 6;
        if (bits >= 8) { bits -= 8; if (p >= cap) return 0; out[p++] = (uint8_t)(acc>>bits); }
    }
    return p;
}

static void put_u32(uint8_t *b, size_t off, uint32_t v) {
    for (int i = 0; i < 4; i++) b[off+i] = (uint8_t)(v >> (24-8*i));
}
static uint32_t get_u32(const uint8_t *b, size_t off) {
    uint32_t v=0; for (int i=0;i<4;i++) v=(v<<8)|b[off+i]; return v;
}
static void put_u64(uint8_t *b, size_t off, uint64_t v) {
    for (int i = 0; i < 8; i++) b[off+i] = (uint8_t)(v >> (56-8*i));
}
static uint64_t get_u64(const uint8_t *b, size_t off) {
    uint64_t v=0; for (int i=0;i<8;i++) v=(v<<8)|b[off+i]; return v;
}

/* ---- 纯 C AES-256-GCM（零第三方依赖，与 JCA AES/GCM/NoPadding 字节级一致） ---- */
static const uint8_t SBOX[256] = {
0x63,0x7c,0x77,0x7b,0xf2,0x6b,0x6f,0xc5,0x30,0x01,0x67,0x2b,0xfe,0xd7,0xab,0x76,
0xca,0x82,0xc9,0x7d,0xfa,0x59,0x47,0xf0,0xad,0xd4,0xa2,0xaf,0x9c,0xa4,0x72,0xc0,
0xb7,0xfd,0x93,0x26,0x36,0x3f,0xf7,0xcc,0x34,0xa5,0xe5,0xf1,0x71,0xd8,0x31,0x15,
0x04,0xc7,0x23,0xc3,0x18,0x96,0x05,0x9a,0x07,0x12,0x80,0xe2,0xeb,0x27,0xb2,0x75,
0x09,0x83,0x2c,0x1a,0x1b,0x6e,0x5a,0xa0,0x52,0x3b,0xd6,0xb3,0x29,0xe3,0x2f,0x84,
0x53,0xd1,0x00,0xed,0x20,0xfc,0xb1,0x5b,0x6a,0xcb,0xbe,0x39,0x4a,0x4c,0x58,0xcf,
0xd0,0xef,0xaa,0xfb,0x43,0x4d,0x33,0x85,0x45,0xf9,0x02,0x7f,0x50,0x3c,0x9f,0xa8,
0x51,0xa3,0x40,0x8f,0x92,0x9d,0x38,0xf5,0xbc,0xb6,0xda,0x21,0x10,0xff,0xf3,0xd2,
0xcd,0x0c,0x13,0xec,0x5f,0x97,0x44,0x17,0xc4,0xa7,0x7e,0x3d,0x64,0x5d,0x19,0x73,
0x60,0x81,0x4f,0xdc,0x22,0x2a,0x90,0x88,0x46,0xee,0xb8,0x14,0xde,0x5e,0x0b,0xdb,
0xe0,0x32,0x3a,0x0a,0x49,0x06,0x24,0x5c,0xc2,0xd3,0xac,0x62,0x91,0x95,0xe4,0x79,
0xe7,0xc8,0x37,0x6d,0x8d,0xd5,0x4e,0xa9,0x6c,0x56,0xf4,0xea,0x65,0x7a,0xae,0x08,
0xba,0x78,0x25,0x2e,0x1c,0xa6,0xb4,0xc6,0xe8,0xdd,0x74,0x1f,0x4b,0xbd,0x8b,0x8a,
0x70,0x3e,0xb5,0x66,0x48,0x03,0xf6,0x0e,0x61,0x35,0x57,0xb9,0x86,0xc1,0x1d,0x9e,
0xe1,0xf8,0x98,0x11,0x69,0xd9,0x8e,0x94,0x9b,0x1e,0x87,0xe9,0xce,0x55,0x28,0xdf,
0x8c,0xa1,0x89,0x0d,0xbf,0xe6,0x42,0x68,0x41,0x99,0x2d,0x0f,0xb0,0x54,0xbb,0x16};

static void aes_expand(const uint8_t key[32], uint8_t rk[240]) {
    uint8_t t[4];
    memcpy(rk, key, 32);
    size_t bytes = 32; uint8_t rcon = 1;
    while (bytes < 240) {
        memcpy(t, rk+bytes-4, 4);
        if (bytes % 32 == 0) {
            uint8_t x = t[0]; t[0]=t[1]; t[1]=t[2]; t[2]=t[3]; t[3]=x;
            for (int i=0;i<4;i++) t[i]=SBOX[t[i]];
            t[0] ^= rcon; rcon = (uint8_t)((rcon<<1) ^ ((rcon&0x80)?0x1b:0));
        } else if (bytes % 32 == 16) {
            for (int i=0;i<4;i++) t[i]=SBOX[t[i]];
        }
        for (int i=0;i<4;i++) rk[bytes+i] = rk[bytes-32+i] ^ t[i];
        bytes += 4;
    }
}
static void add_rk(uint8_t s[16], const uint8_t *rk) {
    for (int i=0;i<16;i++) s[i] ^= rk[i];
}
static void sub_shift(uint8_t s[16]) {
    uint8_t t[16];
    /* AES 列主序：s[r+4c]；行 r 左移 r */
    for (int c=0;c<4;c++) for (int r=0;r<4;r++) t[r+4*c] = SBOX[s[r+4*((c+r)%4)]];
    memcpy(s,t,16);
}
static uint8_t xtime(uint8_t x) { return (uint8_t)((x<<1) ^ ((x&0x80)?0x1b:0)); }
static void mix_cols(uint8_t s[16]) {
    for (int c=0;c<4;c++) {
        uint8_t *p = s+4*c;
        uint8_t a0=p[0],a1=p[1],a2=p[2],a3=p[3];
        uint8_t t = a0^a1^a2^a3;
        p[0] ^= t ^ xtime(a0^a1);
        p[1] ^= t ^ xtime(a1^a2);
        p[2] ^= t ^ xtime(a2^a3);
        p[3] ^= t ^ xtime(a3^a0);
    }
}
static void aes_block(const uint8_t in[16], uint8_t out[16], const uint8_t rk[240]) {
    uint8_t s[16]; memcpy(s,in,16);
    add_rk(s, rk);
    for (int round=1; round<=14; round++) {
        sub_shift(s);
        if (round<14) mix_cols(s);
        add_rk(s, rk+16*round);
    }
    memcpy(out,s,16);
}
static void gf_mul(const uint8_t x[16], const uint8_t y[16], uint8_t out[16]) {
    uint8_t z[16]; memset(z,0,16);
    uint8_t v[16]; memcpy(v,y,16);
    for (int i=0;i<128;i++) {
        if ((x[i/8] >> (7-(i%8))) & 1) for (int j=0;j<16;j++) z[j]^=v[j];
        int lsb = v[15]&1;
        for (int j=15;j>0;j--) v[j] = (uint8_t)((v[j]>>1)|((v[j-1]&1)<<7));
        v[0] = (uint8_t)(v[0]>>1);
        if (lsb) v[0] ^= 0xe1;
    }
    memcpy(out,z,16);
}
static void ghash(const uint8_t H[16], const uint8_t *aad, size_t alen,
                  const uint8_t *ct, size_t clen, uint8_t out[16]) {
    uint8_t y[16]; memset(y,0,16);
    size_t off = 0;
    while (off < alen) {
        uint8_t b[16]; memset(b,0,16);
        size_t n = alen-off < 16 ? alen-off : 16;
        memcpy(b, aad+off, n);
        for (int i=0;i<16;i++) y[i] ^= b[i];
        uint8_t t[16]; gf_mul(y,H,t); memcpy(y,t,16);
        off += n;
    }
    off = 0;
    while (off < clen) {
        uint8_t b[16]; memset(b,0,16);
        size_t n = clen-off < 16 ? clen-off : 16;
        memcpy(b, ct+off, n);
        for (int i=0;i<16;i++) y[i] ^= b[i];
        uint8_t t[16]; gf_mul(y,H,t); memcpy(y,t,16);
        off += n;
    }
    uint8_t lb[16]; memset(lb,0,16);
    uint64_t ab = (uint64_t)alen*8, cb = (uint64_t)clen*8;
    for (int i=0;i<8;i++) { lb[i]=(uint8_t)(ab>>(56-8*i)); lb[8+i]=(uint8_t)(cb>>(56-8*i)); }
    for (int i=0;i<16;i++) y[i] ^= lb[i];
    uint8_t t[16]; gf_mul(y,H,t); memcpy(out,t,16);
}
static void inc32(uint8_t j[16]) {
    for (int i=15;i>=12;i--) { if (++j[i]) break; }
}
/* ct = AES-CTR(明文) || tag(16)，tag = AES(J0) XOR GHASH(AAD, C, len) */
int gcm_encrypt(const uint8_t key[32], const uint8_t iv[12],
                       const uint8_t *aad, size_t alen,
                       const uint8_t *pt, size_t plen,
                       uint8_t *ct, size_t *clen) {
    uint8_t rk[240]; aes_expand(key, rk);
    uint8_t H[16], zero[16]; memset(zero,0,16); aes_block(zero,H,rk);
    uint8_t J0[16]; memcpy(J0,iv,12); J0[12]=0; J0[13]=0; J0[14]=0; J0[15]=1;
    uint8_t ctr[16]; memcpy(ctr,J0,16);
    size_t p = 0;
    while (p < plen) {
        inc32(ctr);
        uint8_t ks[16]; aes_block(ctr,ks,rk);
        size_t n = plen-p < 16 ? plen-p : 16;
        for (size_t i=0;i<n;i++) ct[p+i] = pt[p+i]^ks[i];
        p += n;
    }
    uint8_t gh[16]; ghash(H,aad,alen,ct,plen,gh);
    uint8_t ej0[16]; aes_block(J0,ej0,rk);
    for (int i=0;i<16;i++) ct[plen+i] = ej0[i]^gh[i];
    *clen = plen+16;
    return 0;
}
int gcm_decrypt(const uint8_t key[32], const uint8_t iv[12],
                       const uint8_t *aad, size_t alen,
                       const uint8_t *ct, size_t clen,
                       uint8_t *pt, size_t *plen) {
    if (clen < 16) return -1;
    size_t body = clen-16;
    uint8_t rk[240]; aes_expand(key, rk);
    uint8_t H[16], zero[16]; memset(zero,0,16); aes_block(zero,H,rk);
    uint8_t J0[16]; memcpy(J0,iv,12); J0[12]=0; J0[13]=0; J0[14]=0; J0[15]=1;
    uint8_t gh[16]; ghash(H,aad,alen,ct,body,gh);
    uint8_t ej0[16]; aes_block(J0,ej0,rk);
    uint8_t tag[16];
    for (int i=0;i<16;i++) tag[i]=ej0[i]^gh[i];
    int diff = 0;
    for (int i=0;i<16;i++) diff |= tag[i]^ct[body+i];
    if (diff) return -1;    /* 常数时间 tag 比较：认证失败一律拒绝 */
    uint8_t ctr[16]; memcpy(ctr,J0,16);
    size_t p = 0;
    while (p < body) {
        inc32(ctr);
        uint8_t ks[16]; aes_block(ctr,ks,rk);
        size_t n = body-p < 16 ? body-p : 16;
        for (size_t i=0;i<n;i++) pt[p+i] = ct[p+i]^ks[i];
        p += n;
    }
    *plen = body;
    return 0;
}

int yec_gcm_seal(const uint8_t key[32], const uint8_t iv[12],
                 const uint8_t *aad, size_t alen, const uint8_t *pt, size_t plen,
                 uint8_t *ct, size_t *clen) { return gcm_encrypt(key,iv,aad,alen,pt,plen,ct,clen); }
int yec_gcm_open(const uint8_t key[32], const uint8_t iv[12],
                 const uint8_t *aad, size_t alen, const uint8_t *ct, size_t clen,
                 uint8_t *pt, size_t *plen) { return gcm_decrypt(key,iv,aad,alen,ct,clen,pt,plen); }

int yec_seal(const char *secret, const char *from, const char *to,
             uint32_t epoch, uint32_t seq, uint8_t flags, const char *purpose,
             const char *plain, uint64_t ts,
             const uint8_t salt[16], const uint8_t iv[12],
             char *out, size_t cap) {
    if (!secret || !from || !to || !purpose || !plain || !salt || !iv) return -1;
    char ctx[256], epoch_key[65];
    if (yec_canonical(from, to, ctx, sizeof(ctx))) return -1;
    if (epoch_secret(secret, epoch, ctx, epoch_key)) return -1;
    uint8_t key[32];
    if (yec_derive(epoch_key, salt, 16, purpose, epoch, ctx, key)) return -1;

    size_t plen = strlen(plain);
    uint8_t head[YEC_HEAD_LEN]; memset(head, 0, sizeof(head));
    memcpy(head, "YEC1", 4); head[4]=1; head[5]=1; head[6]=(uint8_t)(flags&0xFF);
    put_u32(head, 7, epoch); put_u32(head, 11, seq); put_u64(head, 15, ts);
    memcpy(head+23, salt, 16); memcpy(head+39, iv, 12);

    /* AAD = 前 51 字节头部 || "YEC/1|"+purpose || canonical(from,to) */
    size_t dlen = strlen(YEC_DOMAIN) + strlen(purpose), clen = strlen(ctx);
    uint8_t aad[512];
    if (YEC_AAD_HEAD + dlen + clen > sizeof(aad)) return -1;
    memcpy(aad, head, YEC_AAD_HEAD);
    memcpy(aad+YEC_AAD_HEAD, YEC_DOMAIN, strlen(YEC_DOMAIN));
    memcpy(aad+YEC_AAD_HEAD+strlen(YEC_DOMAIN), purpose, strlen(purpose));
    memcpy(aad+YEC_AAD_HEAD+dlen, ctx, clen);
    size_t alen = YEC_AAD_HEAD + dlen + clen;

    uint8_t *ct = (uint8_t*)malloc(plen + 16 + 1);
    if (!ct) return -1;
    size_t ctlen = 0;
    int rc = gcm_encrypt(key, iv, aad, alen, (const uint8_t*)plain, plen, ct, &ctlen);
    if (rc) { free(ct); return -1; }
    put_u32(head, YEC_AAD_HEAD, (uint32_t)ctlen);
    size_t total = YEC_HEAD_LEN + ctlen;
    uint8_t *all = (uint8_t*)malloc(total);
    if (!all) { free(ct); return -1; }
    memcpy(all, head, YEC_HEAD_LEN); memcpy(all+YEC_HEAD_LEN, ct, ctlen);
    free(ct);
    size_t need = strlen(YEC_PREFIX) + ((total+2)/3)*4 + 2;
    if (need > cap) { free(all); return -1; }
    size_t p = 0;
    memcpy(out, YEC_PREFIX, 5); p = 5;
    size_t n = b64_encode2(all, total, out+p, cap-p);
    free(all);
    if (!n) return -1;
    return 0;
}

int yec_open(const char *raw, const char *secret, const char *from, const char *to,
             const char *purpose, char *plain_out, size_t cap,
             uint32_t *epoch, uint32_t *seq, uint64_t *ts) {
    if (!raw || strncmp(raw, YEC_PREFIX, 5)) return -1;
    size_t b64len = strlen(raw+5);
    uint8_t *all = (uint8_t*)malloc(b64len*3/4 + 4);
    if (!all) return -1;
    size_t total = b64_decode(raw+5, all, b64len*3/4+4);
    if (total < YEC_HEAD_LEN + 16) { free(all); return -1; }
    if (memcmp(all, "YEC1", 4) || all[4]!=1 || all[5]!=1) { free(all); return -1; }
    uint32_t ep = get_u32(all, 7), sq = get_u32(all, 11);
    uint64_t stamp = get_u64(all, 15);
    size_t ctlen = get_u32(all, YEC_AAD_HEAD);
    if (ctlen < 16 || ctlen != total - YEC_HEAD_LEN) { free(all); return -1; }
    uint64_t now = (uint64_t)time(NULL) * 1000ULL;
    int64_t diff = (int64_t)(now > stamp ? now-stamp : stamp-now);
    if (diff > 300000LL) { free(all); return -1; }

    char ctx[256], epoch_key[65];
    if (yec_canonical(from, to, ctx, sizeof(ctx))) { free(all); return -1; }
    if (epoch_secret(secret, ep, ctx, epoch_key)) { free(all); return -1; }
    uint8_t key[32];
    if (yec_derive(epoch_key, all+23, 16, purpose, ep, ctx, key)) { free(all); return -1; }

    size_t dlen = strlen(YEC_DOMAIN) + strlen(purpose), clen = strlen(ctx);
    uint8_t aad[512];
    if (YEC_AAD_HEAD + dlen + clen > sizeof(aad)) { free(all); return -1; }
    memcpy(aad, all, YEC_AAD_HEAD);
    memcpy(aad+YEC_AAD_HEAD, YEC_DOMAIN, strlen(YEC_DOMAIN));
    memcpy(aad+YEC_AAD_HEAD+strlen(YEC_DOMAIN), purpose, strlen(purpose));
    memcpy(aad+YEC_AAD_HEAD+dlen, ctx, clen);
    size_t alen = YEC_AAD_HEAD + dlen + clen;

    if (cap < ctlen + 1) { free(all); return -1; }
    uint8_t *pt = (uint8_t*)malloc(ctlen + 1);
    if (!pt) { free(all); return -1; }
    size_t plen = 0;
    int rc = gcm_decrypt(key, all+39, aad, alen, all+YEC_HEAD_LEN, ctlen, pt, &plen);
    free(all);
    if (rc) { free(pt); return -1; }   /* 头部/用途/会话任一被篡改 → 认证失败即拒绝 */
    memcpy(plain_out, pt, plen); plain_out[plen] = 0;
    free(pt);
    if (epoch) *epoch = ep;
    if (seq) *seq = sq;
    if (ts) *ts = stamp;
    return (int)plen;
}

/* ---- 64 位滑动窗口防重放 ---- */
typedef struct node { char key[256]; uint64_t high, bitmap; struct node *next; } node;
struct replay { node *head; int sessions; };
void *yec_replay_new(void) { return calloc(1, sizeof(struct replay)); }
void yec_replay_free(void *w) {
    struct replay *r = (struct replay*)w; if (!r) return;
    node *n = r->head;
    while (n) { node *nx = n->next; free(n); n = nx; }
    free(r);
}
static node *find(struct replay *r, const char *key, int create) {
    for (node *n = r->head; n; n = n->next) if (!strcmp(n->key, key)) return n;
    if (!create) return NULL;
    node *n = (node*)calloc(1, sizeof(node));
    if (!n) return NULL;
    snprintf(n->key, sizeof(n->key), "%s", key);
    n->next = r->head; r->head = n; r->sessions++;
    return n;
}
int yec_replay_accept(void *w, const char *key, uint64_t seq) {
    struct replay *r = (struct replay*)w; if (!r || !key) return 0;
    node *n = find(r, key, 0);
    if (!n) return 1;
    if (seq > n->high) return 1;
    uint64_t d = n->high - seq;
    if (d >= YEC_REPLAY_WIDTH) return 0;
    return ((n->bitmap >> d) & 1ULL) ? 0 : 1;
}
int yec_replay_commit(void *w, const char *key, uint64_t seq) {
    struct replay *r = (struct replay*)w; if (!r || !key) return 0;
    node *n = find(r, key, 1); if (!n) return 0;
    if (!yec_replay_accept(w, key, seq)) return 0;   /* 二次检查防并发竞争 */
    if (seq > n->high) {
        uint64_t sh = seq - n->high;
        n->bitmap = sh >= YEC_REPLAY_WIDTH ? 0ULL : (n->bitmap << sh);
        n->high = seq; n->bitmap |= 1ULL;
    } else {
        uint64_t d = n->high - seq;
        n->bitmap |= (1ULL << d);
    }
    return 1;
}
int yec_replay_sessions(void *w) {
    struct replay *r = (struct replay*)w; return r ? r->sessions : 0;
}

/* YEC/1 · Node.js 实现（1.0.38）
 * 纯 node:crypto 标准库独立实现：HKDF-SHA256 域分离、棘轮链、指纹/SAS、
 * YEC1 信封、AES-256-GCM、64 位滑动窗口（BigInt 位图）。
 * CLI： node yec.mjs kat | seal <文本> | open <信封> | window
 */
import { createHash, createHmac, createCipheriv, createDecipheriv } from 'node:crypto';
import { fileURLToPath } from 'node:url';

export const VERSION = 'YEC/1.0.38';
export const PREFIX = 'YEC1:';
export const DOMAIN = 'YEC/1|';
export const HEAD = 51, SALT = 16, IV = 12, TAG = 16;
export const WINDOW_MS = 300000, REPLAY_WIDTH = 64n;
export const PURPOSES = ['msg','ratchet','vault','pay','voip','meta','identity','near','im','arch'];

export const KAT_DERIVE = '8485085096DCD62BD9CA32A4D402EA62D1CB40505E62FBB0C80EA345B8B9B5CF';
export const KAT_CHAIN0 = '5E87FB52DBC9EBF9F818FF2AF739534F1EDAF35582090C7EC901F8FDE6F810E5';
export const KAT_CHAIN1 = '5D83D1F16C4FA5EAAD39E30D9ED4249EAF9CCB897D6311B32C77CD55731BF6E2';

export const CROSS = {
  secret: 'YEC-CROSS-SECRET', from: 'ygA', to: 'ygB', purpose: 'msg',
  plain: 'YEC 跨语言互通测试', epoch: 7, seq: 101,
  salt: Buffer.from(Array.from({length:16}, (_,i)=>(i*7+1)&0xff)),
  iv: Buffer.from(Array.from({length:12}, (_,i)=>(i*3+5)&0xff)),
};

export class YecError extends Error {}

export function canonical(a, b) {
  a = a || ''; b = b || '';
  const x = Buffer.from(a, 'utf8'), y = Buffer.from(b, 'utf8');
  return Buffer.compare(x, y) <= 0 ? `${a}|${b}` : `${b}|${a}`;
}

/** HKDF-SHA256：PRK=HMAC(salt,ikm)，OKM=HMAC(PRK, info||0x01) */
export function derive(ikm, salt, purpose = 'msg', epoch = 0, ctx = '') {
  const prk = createHmac('sha256', salt.length ? salt : Buffer.alloc(0)).update(ikm, 'utf8').digest();
  return createHmac('sha256', prk)
    .update(Buffer.concat([Buffer.from(`${DOMAIN}${purpose}|${epoch}|${ctx}`, 'utf8'), Buffer.from([1])]))
    .digest();
}
export function epochSecret(root, epoch, ctx) {
  return derive(root, Buffer.from(DOMAIN + 'epoch', 'utf8'), 'ratchet', epoch, ctx).toString('hex');
}
export function initialChain(secret, ctx) {
  return derive(secret, Buffer.from(DOMAIN + 'chain0', 'utf8'), 'ratchet', 0, ctx).toString('hex');
}
export function ratchetStep(chainHex) {
  return createHmac('sha256', Buffer.from(chainHex, 'hex'))
    .update(DOMAIN + 'ratchet', 'utf8').digest('hex');
}
export function fingerprint(pubHex) {
  const h = createHash('sha256').update(pubHex, 'utf8').digest('hex').slice(0, 32).toUpperCase();
  return h.match(/.{4}/g).join('-');
}
export function sas(shared) {
  const d = createHash('sha256').update(shared, 'utf8').digest();
  const v = d.readUInt32BE(0);
  return String(Math.abs(v % 1000000)).padStart(6, '0');
}

const b64e = (b) => b.toString('base64url');
const b64d = (s) => Buffer.from(s, 'base64url');
const u32 = (v) => { const b = Buffer.alloc(4); b.writeUInt32BE(v >>> 0, 0); return b; };
const u64 = (v) => { const b = Buffer.alloc(8); b.writeBigUInt64BE(BigInt(v), 0); return b; };

export function seal(secret, from, to, plain, opt = {}) {
  const { epoch = 0, seq = 0, flags = 0, purpose = 'msg',
          ts = Date.now(), salt = CROSS.salt, iv = CROSS.iv } = opt;
  if (!PURPOSES.includes(purpose)) throw new YecError('未知用途域：' + purpose);
  const ctx = canonical(from, to);
  const ek = epochSecret(secret, epoch, ctx);
  const key = derive(ek, salt, purpose, epoch, ctx);
  const head = Buffer.concat([
    Buffer.from('YEC1'), Buffer.from([1, 1, flags & 0xff]),
    u32(epoch), u32(seq), u64(ts), salt, iv,
  ]);
  const aad = Buffer.concat([head, Buffer.from(DOMAIN + purpose, 'utf8'), Buffer.from(ctx, 'utf8')]);
  const c = createCipheriv('aes-256-gcm', key, iv, { authTagLength: TAG });
  c.setAAD(aad);
  const body = Buffer.concat([c.update(plain, 'utf8'), c.final(), c.getAuthTag()]);
  return PREFIX + b64e(Buffer.concat([head, u32(body.length), body]));
}

export function openEnv(raw, secret, from, to, purpose = 'msg') {
  if (!raw.startsWith(PREFIX)) throw new YecError('非 YEC1 信封');
  const all = b64d(raw.slice(PREFIX.length));
  if (all.length < HEAD + 4 + TAG) throw new YecError('信封过短');
  const head = all.subarray(0, HEAD), ctlen = all.readUInt32BE(HEAD);
  if (head.subarray(0, 4).toString() !== 'YEC1' || head[4] !== 1 || head[5] !== 1)
    throw new YecError('MAGIC/VER/ALG 不符');
  const flags = head[6];
  const epoch = head.readUInt32BE(7), seq = head.readUInt32BE(11);
  const ts = Number(head.readBigUInt64BE(15));
  const salt = head.subarray(23, 39), iv = head.subarray(39, 51);
  const ct = all.subarray(HEAD + 4);
  if (ctlen < TAG || ctlen !== ct.length) throw new YecError('密文长度不符');
  if (Math.abs(Date.now() - ts) > WINDOW_MS) throw new YecError('超出 5 分钟有效窗口');
  const ctx = canonical(from, to);
  const ek = epochSecret(secret, epoch, ctx);
  const key = derive(ek, salt, purpose, epoch, ctx);
  const aad = Buffer.concat([head, Buffer.from(DOMAIN + purpose, 'utf8'), Buffer.from(ctx, 'utf8')]);
  const d = createDecipheriv('aes-256-gcm', key, iv, { authTagLength: TAG });
  d.setAAD(aad);
  d.setAuthTag(ct.subarray(ct.length - TAG));
  const plain = Buffer.concat([d.update(ct.subarray(0, ct.length - TAG)), d.final()]); // tag 失败即抛
  return { plain: plain.toString('utf8'), epoch, seq, ts, flags };
}

/** 64 位滑动窗口（BigInt 位图，支持乱序到达） */
export class ReplayWindow {
  constructor() { this.s = new Map(); }
  accept(key, seq) {
    if (!this.s.has(key)) return true;
    const { high, bits } = this.s.get(key);
    if (seq > high) return true;
    const d = BigInt(high - seq);
    if (d >= REPLAY_WIDTH) return false;
    return ((bits >> d) & 1n) === 0n;
  }
  commit(key, seq) {
    if (!this.accept(key, seq)) return false;
    if (!this.s.has(key)) { this.s.set(key, { high: seq, bits: 1n }); return true; }
    const { high, bits } = this.s.get(key);
    if (seq > high) {
      const sh = BigInt(seq - high);
      this.s.set(key, { high: seq, bits: (sh >= REPLAY_WIDTH ? 0n : bits << sh) | 1n });
    } else {
      this.s.set(key, { high, bits: bits | (1n << BigInt(high - seq)) });
    }
    return true;
  }
  sessions() { return this.s.size; }
}

export function kat() {
  const salt = Buffer.from(Array.from({length:16}, (_,i)=>(i*7+1)&0xff));
  return {
    lang: 'node', version: VERSION,
    derive: derive('YEC-KAT-IKM', salt, 'msg', 0, 'ygKATA|ygKATB').toString('hex').toUpperCase(),
    chain0: initialChain('YEC-KAT-IKM', 'ygKATA|ygKATB').toUpperCase(),
    chain1: ratchetStep(initialChain('YEC-KAT-IKM', 'ygKATA|ygKATB')).toUpperCase(),
  };
}

/* ---- CLI ---- */
if (process.argv[1] && fileURLToPath(import.meta.url) === process.argv[1]) {
  const [cmd, arg] = process.argv.slice(2);
  try {
    if (cmd === 'kat') console.log(JSON.stringify(kat()));
    else if (cmd === 'seal') console.log(seal(CROSS.secret, CROSS.from, CROSS.to,
      arg || CROSS.plain, { epoch: CROSS.epoch, seq: CROSS.seq, purpose: CROSS.purpose,
        salt: CROSS.salt, iv: CROSS.iv }));
    else if (cmd === 'open') console.log(openEnv(arg, CROSS.secret, CROSS.to, CROSS.from, CROSS.purpose).plain);
    else if (cmd === 'window') {
      const w = new ReplayWindow();
      let ok = true;
      for (const s of [3003, 3001, 3002]) ok = ok && w.accept('js-window', s) && w.commit('js-window', s);
      ok = ok && !w.accept('js-window', 3001) && !w.accept('js-window', 2903)
              && w.accept('js-window', 3067);
      console.log(JSON.stringify({ lang: 'node', window: !!ok, sessions: w.sessions() }));
      if (!ok) process.exitCode = 1;
    } else process.exitCode = 1;
  } catch (e) {
    console.error('YEC Node 失败：' + e.message);
    process.exitCode = 1;
  }
}

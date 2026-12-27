// 플레이스토어 그림 만들기: node store/src/render.js <글꼴 폴더>
// 글꼴(Pretendard, Noto Sans SC)은 npm pack 으로 받아 풀어 둔 폴더를 넘긴다. 화면 그림은 앱 코드를 본떠 그린 시안이다.
const { chromium } = require('playwright');
const fs = require('fs'), path = require('path');
const root = path.resolve(__dirname, '../..'), out = path.join(root, 'store/images');
const fonts = path.resolve(process.argv[2]);
const fg = 'data:image/png;base64,' + fs.readFileSync(path.join(root, 'android/app/src/main/res/drawable-nodpi/ic_launcher_foreground.png')).toString('base64');
const dir = p => fs.readdirSync(fonts).find(d => d.startsWith(p) && fs.statSync(path.join(fonts, d)).isDirectory());
const pre = path.join(fonts, dir('pretendard'), 'package/dist/web/static');
const sc = path.join(fonts, dir('fontsource-noto-sans-sc'), 'package');
const css = `<link rel="stylesheet" href="file://${pre}/pretendard.css"><link rel="stylesheet" href="file://${sc}/400.css"><link rel="stylesheet" href="file://${sc}/700.css"><style>
*{margin:0;padding:0;box-sizing:border-box}body{font-family:Pretendard,'Noto Sans SC','Noto Color Emoji',sans-serif;color:#191919;word-break:keep-all}
.zh{font-family:'Noto Sans SC',sans-serif}</style>`;
const bg = 'linear-gradient(135deg,#22DC82,#04994A)';

const icon = `<div style="width:512px;height:512px;background:${bg};position:relative;overflow:hidden">
<img src="${fg}" style="position:absolute;width:527px;height:527px;left:-8px;top:-23px"></div>`;

const feature = `<div style="width:1024px;height:500px;background:${bg};display:flex;align-items:center;color:#fff;overflow:hidden">
<img src="${fg}" style="width:470px;height:470px;margin-left:10px">
<div style="margin-left:6px"><div style="font-size:108px;font-weight:800;letter-spacing:-3px">바로통</div>
<div style="font-size:38px;font-weight:700;margin-top:6px">거래처 채팅, 복사하면 바로 번역</div>
<div style="font-size:27px;opacity:.9;margin-top:14px">중국어 답장 후보까지 · 거래 문장집</div></div></div>`;

// 휴대폰 화면 (360x640dp 를 3배로)
const shot = (h1, h2, screen) => `<div style="width:360px;height:640px;background:${bg};position:relative;overflow:hidden">
<div style="color:#fff;text-align:center;padding:30px 20px 0"><div style="font-size:27px;font-weight:800;letter-spacing:-.8px;line-height:1.25">${h1}</div>
<div style="font-size:14px;margin-top:8px;opacity:.95">${h2}</div></div>
<div style="position:absolute;left:30px;right:30px;top:146px;bottom:-24px;background:#ededed;border:7px solid #12301f;border-radius:34px;overflow:hidden">${screen}</div></div>`;
const pill = (t, p) => `<div style="flex:1;text-align:center;font-weight:700;font-size:13px;padding:10px;border-radius:22px;${p ? 'background:#07C160;color:#fff' : 'background:#F3FBF6;color:#07A050;border:1px solid #CFE9D9'}">${t}</div>`;
const chip = t => `<span style="display:inline-block;background:#FFF8EC;border:1px solid #F3D9A8;color:#8A5A00;font-weight:700;border-radius:14px;padding:4px 11px;margin-right:6px;font-size:13px">${t}</span>`;
const sheet = inner => `<div style="position:absolute;inset:0;background:#0006"></div><div style="position:absolute;left:0;right:0;bottom:24px;background:#fff;border-radius:20px 20px 0 0;padding:14px 14px 18px">
<div style="display:flex;justify-content:space-between;font-size:11px;color:#7a7a7a"><span>바로통</span><span style="color:#07A050;font-weight:700;font-size:12px">📖 문장집&nbsp;&nbsp; ✕</span></div>${inner}</div>`;
const chat = `<div style="padding:16px 12px;font-size:13px"><div class="zh" style="background:#fff;display:inline-block;padding:9px 12px;border-radius:8px;max-width:220px">老板，这款单价12.5元，500个起订，15天交货。</div></div>`;

const s1 = chat + `<div style="position:absolute;right:8px;top:118px;width:52px;height:52px;border-radius:50%;background:#07C160;color:#fff;font-weight:800;font-size:22px;display:flex;align-items:center;justify-content:center;box-shadow:0 4px 12px #0005">번</div>
<div style="position:absolute;left:14px;top:96px;background:#333;color:#fff;border-radius:8px;padding:7px 14px;font-size:12px">복사</div>`;
const s2 = chat + sheet(`<div class="zh" style="font-size:12px;color:#7a7a7a;margin-top:10px">老板，这款单价12.5元，500个起订，15天交货。</div>
<div style="font-size:18px;margin-top:8px;line-height:1.45">사장님, 이 상품은 단가 12.5위안이고 500개부터 주문 가능하며 납기는 15일입니다.</div>
<div style="margin-top:12px">${chip('12.5元')}${chip('500个')}${chip('15天')}</div>
<div style="font-size:11px;color:#07C160;margin-top:8px">✓ 번역 완료 · 숫자는 원문 그대로</div>
<div style="display:flex;gap:8px;margin-top:12px">${pill('🔍 속뜻')}${pill('✍️ 답장 쓰기', 1)}</div>`);
const card = (label, zh, ko, on) => `<div style="border:${on ? '2px solid #07C160;background:#F3FBF6' : '1px solid #e6e6e6'};border-radius:12px;padding:9px 11px;margin-top:8px">
<div style="display:flex;justify-content:space-between;font-size:11px"><span>${label}</span><span style="color:#07C160">${on ? '✓ 복사됨' : ''}</span></div>
<div class="zh" style="font-size:16px;margin-top:4px">${zh}</div><div style="font-size:11px;color:#7a7a7a;margin-top:3px">↩ ${ko}</div></div>`;
const s3 = sheet(`<div style="font-size:13px;color:#7a7a7a;margin-top:8px">단가를 12위안으로 해 주세요</div>
${card('추천', '单价能做到12元吗？', '단가 12위안에 가능할까요?', 1)}
${card('정중하게', '麻烦您看一下，单价能否按12元？', '번거로우시겠지만 12위안으로 가능할까요?')}
${card('근거 제시', '我们数量多，单价请按12元。', '수량이 많으니 12위안으로 부탁드립니다.')}`);
const ph = (ko, zh) => `<div style="background:#fff;border-radius:12px;padding:11px 13px;margin-top:8px"><div style="font-size:11px;color:#7a7a7a">${ko}</div><div class="zh" style="font-size:15px;margin-top:4px">${zh}</div></div>`;

(async () => {
  const data = fs.readFileSync(path.join(root, 'android/app/src/main/java/kr/manos/translator/Phrasebook.kt'), 'utf8');
  // 문장집 화면의 문장은 앱에 실제로 들어 있는 것에서 빈칸 없는 것 5개를 가져온다
  const real = [...data.matchAll(/"([^"{}]*[가-힣][^"{}]*)",\s*"([^"{}]*[\u4e00-\u9fff][^"{}]*)"/g)].slice(0, 5);
  if (real.length < 5) throw new Error('문장집에서 문장을 못 읽음: ' + real.length);
  const s4 = `<div style="background:#07C160;color:#fff;padding:12px 16px"><div style="font-size:17px;font-weight:700">문장집</div><div style="font-size:11px">인터넷 없이 사용할 수 있어요</div></div>
<div style="padding:0 12px">${real.map(m => ph(m[1], m[2])).join('')}</div>`;
  const b = await chromium.launch();
  const page = await b.newPage();
  const make = async (name, html, w, h, scale) => {
    const tmp = path.join(require('os').tmpdir(), 'store-' + name + '.html');
    fs.writeFileSync(tmp, '<meta charset="utf-8">' + css + html);
    const p = await b.newPage({ viewport: { width: w, height: h }, deviceScaleFactor: scale });
    await p.goto('file://' + tmp);
    await p.evaluate(() => document.fonts.ready);
    await p.screenshot({ path: path.join(out, name + '.png') });
    await p.close();
  };
  await make('icon-512', icon, 512, 512, 1);
  await make('feature-1024x500', feature, 1024, 500, 1);
  await make('screen-1', shot('복사하고<br>초록 버튼 한 번', '채팅 앱을 벗어나지 않아요', s1), 360, 640, 3);
  await make('screen-2', shot('숫자는 원문 그대로<br>바로 번역', '단가 · 수량 · 납기를 따로 표시', s2), 360, 640, 3);
  await make('screen-3', shot('한국어로 쓰면<br>중국어 후보 3개', '고르면 복사, 보내기는 직접', s3), 360, 640, 3);
  await make('screen-4', shot('인터넷이 없어도<br>거래 문장집', '눌러서 복사하고 소리로 듣기', s4), 360, 640, 3);
  await b.close();
})();

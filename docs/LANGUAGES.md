# Languages

**v0.79.0 r2** adds twelve interface languages. Earlier APKs have an English
interface. The language packs are bundled; selecting a language never contacts
a translation service.

Choose **Settings → App language**, or use Android's per-app language setting
on Android 13 and newer. **Follow phone language** is the default. The in-app
picker also works on Android 8–12. Switching language keeps pairing and saved
view/module keys intact and redraws placed widgets from their saved snapshot.

| Language | Name in the picker | README |
| --- | --- | --- |
| English | English | [English](../README.md) |
| Gujarati | ગુજરાતી | [ગુજરાતી](../README.gu.md) |
| Hindi | हिन्दी | [हिन्दी](../README.hi.md) |
| Simplified Chinese | 简体中文 | [简体中文](../README.zh-CN.md) |
| Traditional Chinese | 繁體中文 | [繁體中文](../README.zh-TW.md) |
| Korean | 한국어 | [한국어](../README.ko.md) |
| Japanese | 日本語 | [日本語](../README.ja.md) |
| Brazilian Portuguese | Português (Brasil) | [Português (Brasil)](../README.pt-BR.md) |
| Spanish | Español | [Español](../README.es.md) |
| Bengali | বাংলা | [বাংলা](../README.bn.md) |
| Tamil | தமிழ் | [தமிழ்](../README.ta.md) |
| Telugu | తెలుగు | [తెలుగు](../README.te.md) |

Each README is a short translation of the main page with the Pages widget in
that language. The English README has every detail. GitHub always opens the
English README first; the language bar at the top of each README links to the
others.

Everything the app writes itself is translated: controls, explanations, widget
labels, connection and update errors, service status, common quota window names
(Weekly, Session, 5-hour, Credits…), durations such as "3d 7h", and month and
weekday names. Numbers stay the same in every language: Western digits, K/M/B,
percentages and currency amounts, so figures line up in charts and widgets.
Tool, provider, model and plan names, projects, session titles, notes, quota
windows the app doesn't know and remote error text remain as reported.
Diagnostic report field names remain stable English keys for troubleshooting.

[The glossary](GLOSSARY.md) lists the word I use for each idea in every language.
Check it before adding or changing a string, so one thing keeps one name.

I check resource coverage, format placeholders, emulator switching, font fallback
and captured dashboard/widget renders. These checks do not replace native-speaker
wording review. Corrections are welcome: include the language, current wording,
suggested wording and the screen, using synthetic or redacted examples.

## 中文快速开始

Token Monitor Android 是桌面 Token Monitor 的只读移动看板。查看 Token 用量、
费用估算、账户额度、模型、项目、会话与历史趋势，无需在手机上重新采集数据。

从本仓库的 [Releases](https://github.com/The-Minion-oOo/token-monitor-android/releases/latest)
下载 APK。在桌面应用中启用 Hub，推荐通过 Tailscale 连接。首次配对输入 Hub 地址
和共享密钥。手机不会控制桌面，也不会读取对话正文。r2 可在应用语言设置中选择简体中文或繁體中文。

## Quick introductions

**Español:** Consulta el uso de tokens, los costes estimados, las cuotas y las
tendencias de tu escritorio desde Android. Los datos se recopilan en el
escritorio; el teléfono muestra un panel de solo lectura.

**हिन्दी:** अपने डेस्कटॉप के टोकन उपयोग, अनुमानित लागत, कोटा और रुझान Android पर
देखें। डेटा डेस्कटॉप पर एकत्र होता है; फ़ोन केवल जानकारी दिखाता है।

**ગુજરાતી:** તમારા ડેસ્કટોપના ટોકન વપરાશ, અંદાજિત ખર્ચ, ક્વોટા અને વલણો Android પર
જુઓ. ડેટા ડેસ્કટોપ પર એકત્ર થાય છે; ફોન માત્ર માહિતી દર્શાવે છે.

**বাংলা:** Android-এ আপনার ডেস্কটপের টোকেন ব্যবহার, আনুমানিক খরচ, কোটা ও প্রবণতা
দেখুন। তথ্য ডেস্কটপে সংগ্রহ করা হয়; ফোন শুধু সেই তথ্য দেখায়।

**தமிழ்:** உங்கள் கணினியின் டோக்கன் பயன்பாடு, மதிப்பிடப்பட்ட செலவு, ஒதுக்கீடு மற்றும்
போக்குகளை Android-இல் பாருங்கள். தரவு கணினியில் சேகரிக்கப்படுகிறது; தொலைபேசி அதை மட்டும் காட்டுகிறது.

**తెలుగు:** మీ డెస్క్‌టాప్ టోకెన్ వినియోగం, అంచనా ఖర్చు, కోటా మరియు ధోరణులను
Androidలో చూడండి. డేటా డెస్క్‌టాప్‌లో సేకరించబడుతుంది; ఫోన్ ఆ సమాచారాన్ని మాత్రమే చూపిస్తుంది.

**日本語:** デスクトップのトークン使用量、推定コスト、利用枠、傾向を Android で確認できます。
データ収集はデスクトップで行い、スマートフォンは読み取り専用で表示します。

**한국어:** 데스크톱의 토큰 사용량, 예상 비용, 할당량과 추세를 Android에서 확인하세요.
데이터는 데스크톱에서 수집하며 휴대전화는 읽기 전용으로 표시합니다.

**Português (Brasil):** Acompanhe tokens, custos estimados, cotas e tendências
do desktop no Android. A coleta fica no desktop; o celular exibe um painel
somente de leitura.

[Install and update](INSTALL.md) · [Pairing](PAIRING.md) · [Desktop coverage](DESKTOP_PARITY.md)

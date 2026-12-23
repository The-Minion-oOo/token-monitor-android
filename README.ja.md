<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/images/readme-banner-dark.webp">
    <img src="docs/images/readme-banner-light.webp" alt="Token Monitor for Android" width="100%">
  </picture>
</p>

<h1 align="center">Token Monitor for Android</h1>

<p align="center">
  <a href="README.md">English</a> ·
  <a href="README.gu.md">ગુજરાતી</a> ·
  <a href="README.hi.md">हिन्दी</a> ·
  <a href="README.zh-CN.md">简体中文</a> ·
  <a href="README.zh-TW.md">繁體中文</a> ·
  <a href="README.ko.md">한국어</a> ·
  <b>日本語</b> ·
  <a href="README.pt-BR.md">Português (Brasil)</a> ·
  <a href="README.es.md">Español</a> ·
  <a href="README.bn.md">বাংলা</a> ·
  <a href="README.ta.md">தமிழ்</a> ·
  <a href="README.te.md">తెలుగు</a>
</p>

<p align="center">
  <a href="https://github.com/The-Minion-oOo/token-monitor-android/releases/latest"><b>APK をダウンロード</b></a> ·
  <a href="docs/PAIRING.md">ペアリングガイド（英語）</a>
</p>

デスクトップの Token Monitor の使用状況を Android で確認できます。トークン、推定コスト、利用枠、モデル、プロジェクト、傾向を表示します。データ収集はデスクトップで行い、スマートフォンは読み取るだけです。

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/images/widget-language-ja.png">
    <img src="docs/images/widget-language-ja-porcelain.png" alt="日本語で表示した Pages ウィジェット（サンプルデータ）" width="560">
  </picture>
</p>

## できること

- 今日・今月・全期間の合計と推定コスト
- アカウントの利用枠とリセット時刻
- ツール、モデル、デバイス、プロジェクト、セッション
- 傾向、連続記録、共有できる週間レポート
- ライブ更新に対応したホーム画面ウィジェット
- 12 言語と、ライト・ダークのテーマ

## はじめに

1. [Releases](https://github.com/The-Minion-oOo/token-monitor-android/releases/latest) から APK をダウンロードします（Android 8 以降）。
2. デスクトップで **Settings → Multi-device Sync** を開き、**Host Hub** を選びます。
3. ホーム Wi-Fi：同じ Wi-Fi に接続し、「**Wi-Fi をメイン Hub アドレスとして使用する**」をオンにして「**見つける**」をタップします。「**Hub シークレット**」を貼り付けて「**接続する**」をタップします。
4. 外出先では：Tailscale を使い、`100.` で始まるアドレスを「**Hub アドレス**」に入力します。

まだペアリングしない場合は、ようこそ画面で「**サンプルデータを試す**」を選びます。

## プライバシー

アプリは Hub を読み取るだけで、デスクトップを変更できません。広告や分析はありません。Hub シークレットは Android Keystore に保存されます。

---

<sub>このページは簡単な翻訳です。詳しくは[英語の README](README.md) をご覧ください。表現の誤りに気づいたら[言語のページ](docs/LANGUAGES.md)をご覧ください。</sub>

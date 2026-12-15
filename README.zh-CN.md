<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/images/readme-banner-dark.png">
    <img src="docs/images/readme-banner-light.png" alt="Token Monitor Android：首页、趋势和额度页面以及 Pages 小组件，均使用虚构数据。" width="100%">
  </picture>
</p>

# Token Monitor Android

<p align="center">
  <a href="README.md">English</a> ·
  <a href="README.gu.md">ગુજરાતી</a> ·
  <a href="README.hi.md">हिन्दी</a> ·
  <b>简体中文</b> ·
  <a href="README.zh-TW.md">繁體中文</a> ·
  <a href="README.ko.md">한국어</a> ·
  <a href="README.ja.md">日本語</a> ·
  <a href="README.pt-BR.md">Português (Brasil)</a> ·
  <a href="README.es.md">Español</a> ·
  <a href="README.bn.md">বাংলা</a> ·
  <a href="README.ta.md">தமிழ்</a> ·
  <a href="README.te.md">తెలుగు</a>
</p>

<p align="center">
  <a href="https://github.com/The-Minion-oOo/token-monitor-android/releases/latest"><b>下载 APK</b></a> ·
  <a href="docs/PAIRING.md">连接指南（英文）</a> ·
  <a href="docs/LANGUAGES.md">语言说明</a>
</p>

把桌面 Token Monitor 的用量看板带到手机上：Token 总量、费用估算、账户额度、
工具与模型、设备、项目、会话和历史趋势。桌面负责采集，Android 只读展示，
无需在手机上安装另一套采集器。

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/readme-screens-dark.png">
  <img src="docs/images/readme-screens-light.png" alt="使用虚构数据的五个应用页面：首页、工具费用与模型、趋势、额度和项目。" width="100%">
</picture>

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/images/widget-language-zh-CN.png">
    <img src="docs/images/widget-language-zh-CN-porcelain.png" alt="使用虚构数据的简体中文 Pages 小组件" width="560">
  </picture>
</p>

## 近期更新

当前版本为 **v0.109.0 r3**。左右滑动即可切换视图，向下滚动时标题栏会显示简洁的用量总计。本次也改善了日期显示和各语言的翻译。
小组件会显示配额重置的日期和时间，实时更新结束后会恢复显示上次保存的数据。Android 暂时无法读取加密设置时，已保存的 Hub 仍会保留。
[版本说明](docs/releases/android-v0.109.0-r3.md)。

继续支持 v4 增量实时更新、会话推理强度和火山引擎个人套餐额度。
以下语言、付款和显示功能继续保留。

- **12 种界面语言：** 简体中文、繁體中文、英语、韩语、日语、巴西葡萄牙语、
  西班牙语、印地语、古吉拉特语、孟加拉语、泰米尔语和泰卢固语。小组件也使用所选语言。
- **付款记录更清楚：** 区分订阅与充值，查看充值明细、续订日期、到期日期和备注。
- **额度说明更完整：** 显示重置次数、有效期、重置资格和服务商报告的 Token 明细。
- **只看需要的内容：** 置顶、排序或隐藏工具，选择要显示的额度窗口和服务商信息。
- **以熟悉的货币查看费用：** 支持 USD、CNY、TWD、HKD、INR、EUR、JPY、KRW、BRL，
  使用保存的自动汇率或手动汇率。服务商余额和付款记录保留原始币种。
- **可选实时速率：** 查看近期输出速度或 Token 消耗速率，与会话平均速度分开显示，
  不提高看板更新频率。
- **先预览再分享诊断：** 报告不包含地址、密钥、账户身份、对话文字或缓存响应。

## 开始使用

1. 在 Android 8 或更新版本上安装本仓库 Releases 提供的 APK。
2. 在桌面 Token Monitor 中打开 **Settings → Multi-device Sync**，启用 Hub。
3. 推荐在桌面和手机上安装 Tailscale，加入同一个 tailnet。
4. 在 Android 中输入桌面的 Hub 地址与共享密钥并连接。

也可选择家庭 Wi-Fi，或单独启用已有的公网 HTTPS Hub。公网连接默认关闭，
要求公共 DNS 域名和受系统信任的 HTTPS 证书。手机不会替你开放桌面端口。

## 不打开应用，也能查看

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/readme-widgets-dark.png">
  <img src="docs/images/readme-widgets-light.png" alt="Pages 小组件的四个页面：总览、额度、明细和活跃情况，均使用虚构数据。" width="100%">
</picture>

**Usage** 小组件随尺寸调整内容。**Pages** 小组件在同一张卡片中切换总览、
额度、明细和活跃情况四页。

Refresh 进行一次更新；Live 最多运行一小时，可随时停止。可选的后台刷新
每 30 或 60 分钟检查一次，默认关闭并默认仅使用 Wi-Fi。Android 可能延迟休眠时的更新。

这是独立开发的 Android 伴侣应用。登录服务商、采集、编辑价格/订阅和管理 Hub
仍在桌面完成。手机不会控制电脑，也不会读取对话正文。

[桌面功能对照](docs/DESKTOP_PARITY.md) · [安装与更新](docs/INSTALL.md) ·
[小组件](docs/WIDGETS.md) · [验证记录](docs/VALIDATION.md) · [安全与隐私](docs/SECURITY.md)

手机验证仅适用于注明的版本和场景。v0.83.0 r2 的家庭 Wi-Fi 检查不代表
本版已通过手机验证；Tailscale 故障与更多功能检查仍由 #115 和 #94 跟踪。
[验证记录](docs/VALIDATION.md)。

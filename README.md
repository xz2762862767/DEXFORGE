# DEXFORGE · 破壳

多引擎、可换肤的 Android 脱壳工作台。针对 360 加固、爱加密、梆梆 / SecNeo、腾讯乐固 / 御安全、百度、阿里聚安全、网易易盾、娜迦、几维、顶象、通付盾、Google PairIP 以及自研壳。

> 仅用于自有应用的安全研究、加固效果验证与授权测试。

- 开源作者：**738631760**
- 官方交流群：**925920038**
- 项目地址：https://github.com/xz2762862767/DEXFORGE
- 开源协议：MIT
- 第三方：XZ for Java 1.10（public domain，`libs/xz-1.10.jar`）

## 界面

- 六个底部标签：**脱壳 / 引擎 / 壳库 / 脚本 / 日志 / 设置**
- 极简排版 + 发丝线 + 等宽小字，无玻璃、无渐变；字号整体上调，标题/卡片标题/按钮按层级加粗
- 外观可切换：跟随系统 / 随机 / 深色 / 浅色
- 主题色：默认、随机（每次进入随机挑一个）、10 个手选色板；主按钮、选中态、导航指示条同步换色
- 圆角自适应彩色图标：深蓝渐变底 + 断裂的 D 字标 + 青绿 DEX 宝石

## 脱壳链路

所有引擎都在 `su` 下执行，目标进程会被短暂 `SIGSTOP`，镜像完成后 `SIGCONT`。

| 引擎 | 做法 | 依赖 |
| --- | --- | --- |
| 智能一键 | 先静态识别，再按 内存映射 → 深度扫描 → VDEX → APK 自动兜底 | ROOT |
| 内存映射 | 解析 `/proc/<pid>/maps`，镜像 DEX / Dalvik / memfd 段 | ROOT |
| 深度内存扫描 | 额外遍历全部可读匿名内存，抓壳运行时解密的隐藏 DEX | ROOT |
| 私有目录扫描 | 递归 `/data/data/<pkg>` 抓壳解密后落盘的 dex / vdex | ROOT |
| VDEX / OAT | 复制 `oat/<abi>/base.vdex|odex` 并从中雕刻 DEX | ROOT |
| APK 静态提取 | 解包 `classesN.dex`（含 split APK、`assets/*.dex`） | 可选 ROOT |
| 加固 SO 转储 | 从 maps 把壳的 native 库完整复制出来，供 IDA | ROOT |
| Frida 脚本 | 注入内置脚本 Hook 类加载器，并自动追加内存兜底 | frida-server |
| 强力捕获 | 短冻结 + 多轮增量抓取，对抗反调试与延迟解密 | ROOT |

### 速度
- `su` 常驻 shell：一次授权后，maps / dd / chmod 不再每条命令重新弹一次超级用户
- 候选段按价值排序：Dalvik DEX / memfd 优先，`.dex` 次之，`.vdex/.odex` 后置
- 首轮全扫，后续轮次只重扫匿名 Dalvik 段，避免重复镜像静态文件
- 单次候选上限 160 + 60，跳过系统库、APK 映射与超大 `[anon:dalvik-main space]`

### 附加抓取
首页新增「附加抓取」，用在官方 App：先在目标应用里登录、进入首页，再回来附加当前进程直接抓，不必重新冷启动。

### DEX 修复

每个从内存里雕刻出来的 DEX 都会：

1. 校验 magic / `file_size` / `endian_tag` / `header_size` / `map_off` / `class_defs`
2. 重算 `SHA-1`（写回 12..31）
3. 重算 `Adler32`（写回 8..11）
4. 头部被壳擦掉时按 `map_list` 重建 `file_size / header_size / class_defs`
5. 按大小排序重命名为 `classes_01.dex`、`classes_02.dex` …
6. 生成 `report.txt`（含 SHA-256、类数、来源内存段）

输出同时落在应用私有目录和 `/sdcard/DEXFORGE/<package>/<时间戳>/`。

## 性能与官方企业壳

- **常驻 su shell**：一次授权后所有 maps / dd / chmod 复用同一个 root 会话，不再每条命令弹一次超级用户
- **批量镜像**：每 24 个内存段合成一个 shell 脚本，一次 root 调用完成全部 `dd`，不再一段一次 su
- **候选段优先级**：Dalvik DEX / memfd 先扫，`.dex` 次之，`.vdex/.odex` 后置；跳过系统库、APK 映射和超大 main space
- **增量轮次**：首轮全扫，后续只重扫匿名 Dalvik 段，避免重复镜像静态文件
- **附加抓取**：官方 App 先登录 / 进入首页，再回首页点「附加抓取」，直接抓已加载的 DEX
- **Frida 一键部署**：脚本页可自动下载 frida-server + frida-inject，App 内纯 Java 解压 `.xz`，不依赖 Termux；反调试壳用 `-f` 早期注入反检测脚本

## 对抗检测 / 强力捕获

- 启动后 120–500ms 内进入捕获，避免反调试代码先跑完
- 短冻结 → 镜像 → 恢复 → 间隔几百毫秒再抓，默认多轮增量捕获
- 静态识别到 `ptrace / TracerPid / Frida / Xposed / Magisk` 时自动加轮次、缩短间隔
- 目标进程被杀会自动重启一次，抢在退出前抓取已解密 DEX
- 相邻内存段自动合并，跨页 DEX 也能完整雕刻
- 设置 →「对抗检测」提供 Magisk DenyList 一键隐藏 / 解除（需 Zygisk；KernelSU/APatch 用各自隐藏）

如果壳在检测到 ROOT 后直接拒绝解密，属于目标环境问题：先用 Magisk DenyList + Shamiko 隐藏，再重新脱壳。

## 加固识别与「壳库」

`PackerDetector` 不再只看文件名，而是五路取证（base + split APK 全部扫）：

1. **厂商指纹**：lib 名、assets 名、已定义类名、Manifest 中的 Application / appComponentFactory（split APK 里的 lib 也算）
2. **原生库内容**：读取 so 头部字符串，重命名后的 `libjiagu` 也能从 `jiagu` 符号命中
3. **DEX 结构**：只解析真正 `class_defs` 定义的类，避免把检测工具里的签名字符串误判成 Stub
4. **高熵资源**：扫描 assets 的熵值，定位壳的加密 DEX 负载（支持 `assets/q/f0` 这类混淆名）
5. **行为特征**：`InMemoryDexClassLoader` / `DexClassLoader` 引用、DEX 过小、Manifest Application 类不在可见 DEX

命中商业厂商给 90–99% 置信度；没命中厂商但有多项壳特征时，直接判定「自研 / 未知企业加固」，并列出每一条检测依据。

「壳库」页逐家拆解官方企业加固，而不是只列名字：

- 保护层（DEX 加密 / SO 壳 / VMP / 反调试 / 签名校验 / 完整性校验）
- DEX 还原位置（匿名内存、Dalvik DEX data、私有目录、自定义 ClassLoader）
- 推荐链路（内存映射 → 深度扫描 → 私有目录 → VDEX）
- 厂商专属等待时间与是否深度优先

运行时会读取对应厂商的 `extraWait` 与 `preferDeep`：企业壳启动解密更慢，自动多等几秒；360 / 百度 / 娜迦 / 几维 / 顶象 / 通付盾默认追加深度扫描；已取到 DEX 后还会再扫一轮，捕获延迟解密的部分。

## 内置 Frida 脚本

`assets/scripts/`：

1. `01_universal_dexdump.js` — 进程内扫描 maps，回传所有明文 DEX
2. `02_loader_hook.js` — Hook `DexClassLoader` / `InMemoryDexClassLoader` / `DexFile.loadDex`
3. `03_packer_360.js` — 360 专项：反调试 + StubApp 枚举 + 多轮扫描
4. `04_so_dump.js` — 按 file offset 重组壳的 ELF
5. `05_antidetect.js` — 压制 ROOT / Frida / 调试检测
6. `06_vendor_stub.js` — 监听各企业壳 Stub 加载，接管即扫描

配套宿主机工具 `assets/tools/dexforge_host.py`：

```bash
python3 dexforge_host.py -f com.example.app -l 01_universal_dexdump.js
```

脚本页提供「一键部署」：自动下载 frida-server + frida-inject（需网络、ROOT、Termux 的 xz 或 python3），解压到 `/data/local/tmp` 并启动。检测到反调试时会用 `-f` 早期注入 05_antidetect.js，再进入内存抓取。

脚本通过 `send()` 回传二进制，宿主侧校验、修复并落盘；脚本模式在没有 Frida 的设备上会自动降级到原生内存引擎，不会空手而归。

## 开源 / 反馈

- 作者：738631760
- QQ 群：925920038
- License: MIT
- 发现识别遗漏或脱壳异常，请附上厂商名、`report.txt` 与日志片段提交 Issue。

## 构建

无 Gradle，Termux 手动打包：

```bash
bash build.sh
```

`aapt2 → javac → d8 → zip → apksigner`，产物 `dexforge.apk`。

## 使用

1. 授予 ROOT（Magisk / KernelSU / APatch）
2. 「脱壳」页选择目标应用
3. 选「智能一键」，或到「引擎」页挑具体策略
4. 保持目标应用在前台，等待加载计时结束
5. 完成后在首页看摘要，或打开 `/sdcard/DEXFORGE/...`

## 外观

设置 →「外观」：

- 跟随系统 / 随机 / 深色 / 浅色，即时重建界面（随机模式每次进入随机深浅）
- 主题色：默认、随机、10 个色板；自动计算前景黑/白，保证按钮可读
- 状态栏、导航栏、图标颜色同步切换

## 已知边界

- CompactDex（`cdex001`，Android 10+ 运行时压缩格式）目前只识别、不转换
- 有强反调试的壳可能在被 `SIGSTOP` 后自杀；先用反检测脚本，或改「深度扫描」
- 懒加载的 DEX 需要先在应用里触发对应功能，再重新脱壳
- `/proc/<pid>/mem` 需要内核与 su 策略允许

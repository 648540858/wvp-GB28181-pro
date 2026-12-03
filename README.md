![logo](doc/_media/logo.png)
# 开箱即用的国标28181和部标808+1078协议视频平台

[![Build Status](https://travis-ci.org/xia-chu/ZLMediaKit.svg?branch=master)](https://travis-ci.org/xia-chu/ZLMediaKit)
[![license](http://img.shields.io/badge/license-MIT-green.svg)](https://github.com/xia-chu/ZLMediaKit/blob/master/LICENSE)
[![JAVA](https://img.shields.io/badge/language-java-red.svg)](https://en.cppreference.com/)
[![platform](https://img.shields.io/badge/platform-linux%20|%20macos%20|%20windows-blue.svg)](https://github.com/xia-chu/ZLMediaKit)
[![PRs Welcome](https://img.shields.io/badge/PRs-welcome-yellow.svg)](https://github.com/xia-chu/ZLMediaKit/pulls)


WEB VIDEO PLATFORM是一个基于GB28181-2016、部标808、部标1078标准实现的开箱即用的网络视频平台，负责实现核心信令与设备管理后台部分，支持NAT穿透，支持海康、大华、宇视等品牌的IPC、NVR接入。支持国标级联，支持将不带国标功能的摄像机/直播流/直播推流转发到其他国标平台。

流媒体服务基于@夏楚 ZLMediaKit [https://github.com/ZLMediaKit/ZLMediaKit](https://github.com/ZLMediaKit/ZLMediaKit)   
播放器使用@dexter jessibuca [https://github.com/langhuihui/jessibuca/tree/v3](https://github.com/langhuihui/jessibuca/tree/v3)  
播放器使用@Numberwolf-Yanlong h265web.js [https://github.com/numberwolf/h265web.js](https://github.com/numberwolf/h265web.js)  
前端页面基于vue-admin-template构建 [https://github.com/PanJiaChen/vue-admin-template?tab=readme-ov-file](https://github.com/PanJiaChen/vue-admin-template?tab=readme-ov-file)  

# 应用场景：
- 支持浏览器无插件播放摄像头视频。
- 支持国标设备(摄像机、平台、NVR等)设备接入
- 支持rtsp, rtmp，直播设备设备接入，充分利旧。
- 支持国标级联。多平台级联。跨网视频预览。
- 支持跨网网闸平台互联。


# 快速开始

`application.yml` 默认激活 `standalone` 配置，内置 H2 文件数据库和内存 Redis，不需要安装 MySQL、Redis。

依赖：JDK 21、Maven、Node.js，以及自行准备的 ZLMediaKit。

```bash
# 1. 按需修改默认配置：sip.show-ip、sip.ip、media.ip、media.secret 等
#    文件位置：src/main/resources/application-standalone.yml

# 2. 构建前端（输出到 src/main/resources/static）
cd web
npm install
npm run build:prod
cd ..

# 3. 打包
mvn clean package -Dmaven.test.skip=true

# 4. 启动
java -jar target/wvp-pro-*.jar
```

访问 `http://127.0.0.1:18080`，默认账号 `admin` / `admin`，首次登录需修改密码。

启动前确认 ZLMediaKit 已运行，且 `application-standalone.yml` 中的媒体地址与密钥和 ZLM 一致。数据库文件保存在 `./data`，重启后保留。


# 文档
wvp使用文档 [https://doc.wvp-pro.cn](https://doc.wvp-pro.cn)  
ZLM使用文档 [https://github.com/ZLMediaKit/ZLMediaKit](https://github.com/ZLMediaKit/ZLMediaKit)

# gitee仓库
https://gitee.com/pan648540858/wvp-GB28181-pro.git

# 截图
<table>
    <tr>
        <td ><center><img src="doc/_media/1.png" >登录页面 </center></td>
        <td ><center><img src="doc/_media/2.png" >首页</center></td>
    </tr>
    <tr>
        <td ><center><img src="doc/_media/3.png" >分屏播放 </center></td>
        <td ><center><img src="doc/_media/4.png" >国标设备列表</center></td>
    </tr>
    <tr>
        <td ><center><img src="doc/_media/5.png" >行政区划管理 </center></td>
        <td ><center><img src="doc/_media/8.png" >业务分组管理</center></td>
    </tr>
    <tr>
        <td ><center><img src="doc/_media/6.png" >录制计划</center></td>
        <td ><center><img src="doc/_media/7.png" >平台信息</center></td>
    </tr>
</table>


# 功能特性
- [X] 集成web界面
- [X] 兼容性良好
- [X] 跨平台服务，一次编译多端部署， 可以同时用于x86和arm架构
- [X] 国产环境适配，支持国产服务器部署，支持使用国产数据库，达梦、金仓。
- [X] 接入设备
  - [X] 视频预览
  - [X] 支持主码流子码流切换
  - [X] 无限制接入路数，能接入多少设备只取决于你的服务器性能
  - [X] 云台控制，控制设备转向，拉近，拉远
  - [X] 预置位查询，使用与设置
  - [X] 查询NVR/IPC上的录像与播放，支持指定时间播放与下载
  - [X] 无人观看自动断流，节省流量
  - [X] 视频设备信息同步
  - [X] 离在线监控
  - [X] 支持直接输出RTSP、RTMP、HTTP-FLV、Websocket-FLV、HLS多种协议流地址
  - [X] 支持通过一个流地址直接观看摄像头，无需登录以及调用任何接口
  - [X] 支持UDP和TCP两种国标信令传输模式
  - [X] 支持UDP和TCP两种国标流传输模式
  - [X] 支持检索,通道筛选
  - [X] 支持通道子目录查询
  - [X] 支持过滤音频，防止杂音影响观看
  - [X] 支持国标网络校时
  - [X] 支持播放H264和H265
  - [X] 报警信息处理，支持向前端推送报警信息
  - [X] 语音对讲
  - [X] 支持业务分组和行政区划树自定义展示以及级联推送
  - [X] 支持订阅与通知方法
    - [X] 移动位置订阅
    - [X] 移动位置通知处理
    - [X] 报警事件订阅
    - [X] 报警事件通知处理
    - [X] 设备目录订阅
    - [X] 设备目录通知处理
  -  [X] 移动位置查询和显示
  - [X] 支持手动添加设备和给设备设置单独的密码
-  [X] 支持平台对接接入
-  [X] 支持国标级联
  - [X] 国标通道向上级联
    - [X] WEB添加上级平台
    - [X] 注册
    - [X] 心跳保活
    - [X] 通道选择
    - [X] 支持通道编号自定义, 支持每个平台使用不同的通道编号
    - [X] 通道推送
    - [X] 点播
    - [X] 云台控制
    - [X] 平台状态查询
    - [X] 平台信息查询
    - [X] 平台远程启动
    - [X] 每个级联平台可自定义的虚拟目录
    - [X] 目录订阅与通知
    - [X] 录像查看与播放
    - [X] GPS订阅与通知（直播推流）
    - [X] 语音对讲
  - [X] 支持同时级联到多个上级平台
- [X] 支持自动配置ZLM媒体服务, 减少因配置问题所出现的问题;
- [X] 支持流媒体节点集群，负载均衡。
- [X] 支持启用udp多端口模式, 提高udp模式下媒体传输性能;
- [X] 支持公网部署；
- [X] 支持wvp与zlm分开部署，提升平台并发能力
- [X] 支持拉流RTSP/RTMP，分发为各种流格式，或者推送到其他国标平台
- [X] 支持推流RTSP/RTMP，分发为各种流格式，或者推送到其他国标平台
- [X] 支持推流鉴权
- [X] 支持接口鉴权
- [X] 云端录像，推流/代理/国标视频均可以录制在云端服务器，支持预览和下载
- [X] 支持打包可执行jar和war
- [X] 支持跨域请求，支持前后端分离部署
- [X] 支持Mysql，Postgresql，金仓等数据库
- [X] 支持录制计划, 根据设定的时间对通道进行录制. 暂不支持将录制的内容转发到国标上级
- [X] 支持国标信令集群
- [X] 新增支持部标808和部标1078，大量新特性不一一列表了。支持作为网关被国标上级调用部标设备
- [X] 支持电子地图。支持展示通道位置，支持在地图上修改通道位置。支持了数据分层抽稀数据能力，百万级数据也可以轻松展示。提供标准的矢量瓦片图层，常见地图引擎都可以直接展示。
- [X] 借用zlm闭源版本新能力，可以支持录像保存至s3存储，支持minio。
- [X] **全新虚拟线程支持，极大提升了平台的并发能力，局域网压测轻松接入五万+设备，这不是服务极限，这是我的压测工具和硬件测试服务器的极限，大家可自行测试。生产环境实际性能取决于服务器性能和网络带宽。**
- [X] **支持报警订阅和报警管理，支持报警事件的展示和查询，支持报警时自动获取快照、播放录像。**

# 闭源内容
  - [X] 支持开源所有功能
  - [X] 支持国标28181-2022协议，已经过认证
    - [X] 明确支持H265视频编码和AAC音频编码（开源已经支持）
    - [X] 支持主辅码流切换（开源已经支持）
    - [X] 支持GB18030编码格式，之前GB2312遇到未收录的字符经常有乱码。这个不会了
    - [X] 支持图像抓拍，设备自行抓拍后上传到服务器，速度快省流量
    - [X] PTZ 精准控制：包括控制，查询，订阅位置变化，支持精准设置云台的水平角度，垂直角度，变焦倍数
    - [X] OSD配置
    - [X] 视频画面遮挡配置
    - [X] 支持巡航轨迹迹查询，巡航功能完善（（相当于开源基础上了多了回显））
    - [X] 存储卡管理，支持状态查询，格式化
    - [X] 设备升级
    - [X] 支持目标跟踪，支持网页直接框选位置进行手动跟踪，也支持自动跟踪
    - [X] 设备自带录像计划远程配置
    - [X] 报警录像配置
    - [X] 报警上报开关
    - [X] 视频参数属性配置，支持对视频参数进行设置：包括编码格式，分辨率，帧率，码率，视频码率配置值(固定码率时必选)
    - [X] 支持画面翻转控制，支持设置为基准画面，水平镜像（左右翻转），上下镜像（上下翻转）中心镜像（上下左右都翻转）
    - [X] 支持看守位信息的查询（相当于开源基础上了多了回显）
    - [X] 录像倒放，倒放拖动
    - [X] 同时支持国标28181-2022与国标28181-2016双版本国标级联。可自行选择
  - [X] ONVIF协议
    - 自研协议实现，安全可靠。
    - 设备检索
    - 实时图像预览
    - 录像回放、回放倍速控制
    - 云台控制（八个方向）、预置位控制、绝对定位、看守位、聚焦控制
    - 聚焦控制
    - 设备重启
    - 设备时间设置以及跟系统时间的差值比较
    - 恢复出厂设置
    - 自动获取设备品牌等信息、支持展示DNS信息、支持协议的展示
    - 国标级联点播、自动点播等。
  - [X] **海康-ISUP5.0/ISUP4.0/ISUP2.0/EHome**
    - 设备注册
    - 资源获取
    - 预览
    - 录像查询与回放
    - 云台控制
    - 预置位控制
    - 报警，支持大量报警类型的解析与展示，
      - 绊线检测
      - 区域入侵
      - 移动侦测
      - 逆行检测
      - 徘徊检测
      - 人员聚集
      - 声音异常
      - 设备异常等。
    - 抓图（设备直接上传快照图片到服务器，流量消耗低，无需服务端拉流解码）
    - 对讲支持
    - 设备配置（设备名称、循环录像等配置）
    - 设备信息（设备序列号、类型等）
    - 版本信息（软件、编码、面板、硬件的版本号）
    - 编码配置（主辅码流分辨率、码率、帧率等配置）
    - 图像参数配置（色调、对比度、亮度、饱和度配置）
  - [X] 大华SDK
    - 局域网设备发现
    - 设备主动注册（用于服务器部署在公网时设备的注册）
    - 通道获取
    - 预览
    - 录像回放
    - 录像下载
    - 云台控制，支持预置位控制、巡航组、巡迹、水平旋转、云台速度配置、开机动作、空闲动作、云台限位、定时任务、云台重启
    - 抓图（设备直接上传快照图片到服务器，流量消耗低，无需服务端拉流解码）
    - 喊话（单工）和对讲（双工）
    - 相机配置，包括亮度、对比度、对比度、饱和度、色彩抑制、伽马、锐度、锐度抑制；视角的配置，提供正常、倒影、走廊模式、镜像的配置；曝光、背光、白平衡、日夜模式、数字变倍、聚焦、补光灯、透雾的配置
    - 报警接收
  - [X] 国标35114协议（A级）
    - 双向/单向 SM2 身份认证
    - VKEK 签发与轮换
    - SIP 控制信令 Note 认证
    - CA、平台证书、设备证书全流程管理
    - 状态启停与证书到期展示
  - [X] 国网B接口协议
    - 设备注册
    - 资源获取
    - 预览
    - 云台控制
    - 预置位控制等，
    - 可免费定制支持语音对讲、录像回放和抓拍图像。
    - [X] 支持按权限分配可以使用的通道
    - [X] 支持表格导出
    - [X] 拉流代理支持按照品牌拼接url
    - [X] 播放鉴权，给授权设备无法进行播放，拿到播放地址也不行
  - [X] 内置智能助手（AI Agent）
    - 支持局域网和公网部署，支持多模型接入
    - 支持会话持久化、深度思考、附件和流式输出
    - 文档知识库检索并标注来源
    - 自然语言查询设备、通道、在线状态和资源统计
    - 工具按角色过滤、写操作确认、高危操作仅超管、敏感字段脱敏
    - 自然语言实时预览、录像回放、回放定位与倍速
    - 自然语言录像查询、录像下载、下载进度与停止下载
    - 自然语言云台控制、语音对讲、设备抓图、通道音频和码流类型
    - 自然语言国标设备与通道增删改、目录同步、订阅和 GB35114 证书查询
    - 自然语言媒体节点、流列表、RTP、ZLM 会话和媒体配置查询
    - 自然语言媒体流解码截图，以及关流、RTP 收发、推拉流代理、ZLM 配置修改与重启等受控操作
    - 更多能力正在开发中。。。


# 授权协议
本项目自有代码使用宽松的MIT协议，在保留版权信息的情况下可以自由应用于各自商用、非商业的项目。 但是本项目也零碎的使用了一些其他的开源代码，在商用的情况下请自行替代或剔除； 由于使用本项目而产生的商业纠纷或侵权行为一概与本项目及开发者无关，请自行承担法律风险。 在使用本项目代码时，也应该在授权协议中同时表明本项目依赖的第三方库的协议

# 公众号与知识星球
<img src="doc/_media/gongzhonghao.jpg" width="30%" height="30%">
<img src="doc/_media/shequ.png" width="50%" height="70%">

> 公众号为大家提供WVP最新的开发进展，未来规划等内容。欢迎关注。星球提供技术支持；

> 星球福利：WVP自制28181-2022安装客户端和国标压测平台(持续更新，其他福利产品正在陆续开发中)，加入星球三天后获取下载链接。

> 有偿技术支持，一对一开发辅导，闭源内容合作请发送邮件到648540858@qq.com咨询

# 致谢
感谢作者[夏楚](https://github.com/xia-chu) 提供这么棒的开源流媒体服务框架,并在开发过程中给予支持与帮助。     
感谢作者[dexter langhuihui](https://github.com/langhuihui)和[Numberwolf-Yanlong](https://github.com/numberwolf/h265web.js) 开源这么好用的WEB播放器。      
感谢各位大佬的赞助以及对项目的指正与帮助。包括但不限于代码贡献、问题反馈、资金捐赠等各种方式的支持！以下排名不分先后：  
[lawrencehj](https://github.com/lawrencehj) [Smallwhitepig](https://github.com/Smallwhitepig) [swwhaha](https://github.com/swwheihei)
[hotcoffie](https://github.com/hotcoffie) [xiaomu](https://github.com/nikmu) [TristingChen](https://github.com/TristingChen)
[chenparty](https://github.com/chenparty) [Hotleave](https://github.com/hotleave) [ydwxb](https://github.com/ydwxb)
[ydpd](https://github.com/ydpd) [szy833](https://github.com/szy833) [ydwxb](https://github.com/ydwxb) [Albertzhu666](https://github.com/Albertzhu666)
[mk1990](https://github.com/mk1990) [SaltFish001](https://github.com/SaltFish001)

package com.genersoft.iot.vmp.gb28181;

import com.genersoft.iot.vmp.conf.SipConfig;
import com.genersoft.iot.vmp.conf.UserSetting;
import com.genersoft.iot.vmp.gb28181.bean.GbStringMsgParserFactory;
import com.genersoft.iot.vmp.gb28181.conf.DefaultProperties;
import com.genersoft.iot.vmp.gb28181.transmit.ISIPProcessorObserver;
import com.genersoft.iot.vmp.utils.EnvUtil;
import gov.nist.javax.sip.SipProviderImpl;
import gov.nist.javax.sip.SipStackImpl;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.ObjectUtils;

import javax.sip.*;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

@Slf4j
@Component
public class SipLayer{

	@Autowired
	private SipConfig sipConfig;

	@Autowired
	private ISIPProcessorObserver sipProcessorObserver;

	@Autowired
	private UserSetting userSetting;

	private final Map<String, SipProviderImpl> tcpSipProviderMap = new ConcurrentHashMap<>();
	private final Map<String, SipProviderImpl> udpSipProviderMap = new ConcurrentHashMap<>();
	private final List<String> monitorIps = new ArrayList<>();

	/** Linux 下接口拓扑写在 sysfs 中；非 Linux 时退回现有逻辑 */
	private static final Path SYS_CLASS_NET = Path.of("/sys/class/net");
	/** ARPHRD_NONE：TUN/WireGuard 等无 ARP 设备 */
	private static final int ARPHRD_NONE = 65534;

	@PostConstruct
	public void onApplicationReady(){
		if (ObjectUtils.isEmpty(sipConfig.getIp())) {
			monitorIps.addAll(autoDetectMonitorIps());
			log.info("[自动配置SIP监听网卡] 最终监听地址： {}", String.join(",", monitorIps));
			if (monitorIps.isEmpty()) {
				log.error("[自动配置SIP监听网卡信息失败]， 请手动配置SIP.IP后重新启动");
				System.exit(1);
			}
		}else {
			// 使用逗号分割多个ip
			String separator = ",";
			if (sipConfig.getIp().indexOf(separator) > 0) {
				String[] split = sipConfig.getIp().split(separator);
				monitorIps.addAll(Arrays.asList(split));
			}else {
				monitorIps.add(sipConfig.getIp());
			}
		}
		sipConfig.setMonitorIps(monitorIps);
		if (ObjectUtils.isEmpty(sipConfig.getShowIp())){
			sipConfig.setShowIp(String.join(",", monitorIps));
		}
		SipFactory.getInstance().setPathName("gov.nist");
		if (!monitorIps.isEmpty()) {
			for (String monitorIp : monitorIps) {
				addListeningPoint(monitorIp, sipConfig.getPort());
			}
			if (udpSipProviderMap.size() + tcpSipProviderMap.size() == 0) {
				System.exit(1);
			}
		}
	}

	private void addListeningPoint(String monitorIp, int port){
		SipStackImpl sipStack;
		try {
			sipStack = (SipStackImpl)SipFactory.getInstance().createSipStack(DefaultProperties.getProperties("GB28181_SIP",
					userSetting.getSipLog(), userSetting.isSipCacheServerConnections(), sipConfig.isNioMessageProcessor()));
			sipStack.setMessageParserFactory(new GbStringMsgParserFactory());
		} catch (PeerUnavailableException e) {
			log.error("[SIP SERVER] SIP服务启动失败， 监听地址{}失败,请检查ip是否正确", monitorIp);
			return;
		}

		try {
			ListeningPoint tcpListeningPoint = sipStack.createListeningPoint(monitorIp, port, "TCP");
			SipProviderImpl tcpSipProvider = (SipProviderImpl)sipStack.createSipProvider(tcpListeningPoint);

			tcpSipProvider.setDialogErrorsAutomaticallyHandled();
			tcpSipProvider.addSipListener(sipProcessorObserver);
			tcpSipProviderMap.put(monitorIp, tcpSipProvider);
			log.info("[SIP SERVER] tcp://{}:{} 启动成功", monitorIp, port);
		} catch (TransportNotSupportedException
				 | TooManyListenersException
				 | ObjectInUseException
				 | InvalidArgumentException e) {
			log.error("[SIP SERVER] tcp://{}:{} SIP服务启动失败,请检查端口是否被占用或者ip是否正确"
					, monitorIp, port);
		}

		try {
			ListeningPoint udpListeningPoint = sipStack.createListeningPoint(monitorIp, port, "UDP");

			SipProviderImpl udpSipProvider = (SipProviderImpl)sipStack.createSipProvider(udpListeningPoint);
			udpSipProvider.addSipListener(sipProcessorObserver);
			udpSipProvider.setDialogErrorsAutomaticallyHandled();
			udpSipProviderMap.put(monitorIp, udpSipProvider);

			log.info("[SIP SERVER] udp://{}:{} 启动成功", monitorIp, port);
		} catch (TransportNotSupportedException
				 | TooManyListenersException
				 | ObjectInUseException
				 | InvalidArgumentException e) {
			log.error("[SIP SERVER] udp://{}:{} SIP服务启动失败,请检查端口是否被占用或者ip是否正确"
					, monitorIp, port);
		}
	}

	public SipProviderImpl getUdpSipProvider(String ip) {
		if (udpSipProviderMap.size() == 1) {
			return udpSipProviderMap.values().stream().findFirst().get();
		}
		if (ObjectUtils.isEmpty(ip)) {
			return null;
		}
		return udpSipProviderMap.get(ip);
	}

	public SipProviderImpl getUdpSipProvider() {
		if (udpSipProviderMap.size() != 1) {
			return null;
		}
		return udpSipProviderMap.values().stream().findFirst().get();
	}

	public SipProviderImpl getTcpSipProvider() {
		if (tcpSipProviderMap.size() != 1) {
			return null;
		}
		return tcpSipProviderMap.values().stream().findFirst().get();
	}

	public SipProviderImpl getTcpSipProvider(String ip) {
		if (tcpSipProviderMap.size() == 1) {
			return tcpSipProviderMap.values().stream().findFirst().get();
		}
		if (ObjectUtils.isEmpty(ip)) {
			return null;
		}
		return tcpSipProviderMap.get(ip);
	}

	public String getLocalIp(String deviceLocalIp) {
		if(EnvUtil.isDockerEnv()){
			return sipConfig.getShowIp();
		}
		if (monitorIps.size() == 1) {
			return monitorIps.get(0);
		}
		if (!ObjectUtils.isEmpty(deviceLocalIp)) {
			return deviceLocalIp;
		}
		return getUdpSipProvider().getListeningPoint().getIPAddress();
	}

	/**
	 * Linux 下按接口拓扑排除虚拟网卡（容器网桥/TUN/被接管的从接口），
	 * 非 Linux 时保留现有逻辑（回环 + docker 名前缀），并统一去重。
	 */
	private List<String> autoDetectMonitorIps(){
		Set<String> ips = new LinkedHashSet<>();
		try {
			// 获得本机的所有网络接口
			Enumeration<NetworkInterface> nifs = NetworkInterface.getNetworkInterfaces();
			while (nifs.hasMoreElements()) {
				NetworkInterface nif = nifs.nextElement();
				if (isIgnoredInterface(nif)) {
					continue;
				}
				// 获得与该网络接口绑定的 IP 地址，一般只有一个
				Enumeration<InetAddress> addresses = nif.getInetAddresses();
				while (addresses.hasMoreElements()) {
					InetAddress addr = addresses.nextElement();
					if (addr instanceof Inet4Address
							&& !addr.isLoopbackAddress()
							&& !addr.isLinkLocalAddress()) {
						String ip = addr.getHostAddress();
						// 去重，避免同一地址被监听两次
						if (ips.add(ip)) {
							log.info("[自动配置SIP监听网卡] 网卡接口地址： {}", ip);
						}
					}
				}
			}
		} catch (Exception e) {
			log.error("[读取网卡信息失败]", e);
		}
		return new ArrayList<>(ips);
	}

	/**
	 * 是否不需要监听该网卡：回环、TUN/WireGuard、被 bridge/bond 接管的从接口、容器网桥。
	 * 非 Linux 时只按现有逻辑排除回环和 docker 名前缀。
	 */
	private static boolean isIgnoredInterface(NetworkInterface nif) throws SocketException{
		if (nif.isLoopback()) {
			return true;
		}
		if (!Files.isDirectory(SYS_CLASS_NET)) {
			// 非 Linux 保持现有行为，允许监听多个网卡
			return nif.getName().startsWith("docker");
		}
		Path ifPath = SYS_CLASS_NET.resolve(nif.getName());
		if (readIntQuietly(ifPath.resolve("type")) == ARPHRD_NONE) {
			return true;
		}
		if (Files.exists(ifPath.resolve("master"))){
			// 被 bridge/bond 接管的从接口，IP 不属于它
			return true;
		}
		if (Files.isDirectory(ifPath.resolve("bridge")) && !hasPhysicalSlave(ifPath)){
			return true;
		}
		return false;
	}

	/** bridge 的 brif/ 下只要有一个从口带 /device，就是物理桥，保留 */
	private static boolean hasPhysicalSlave(Path bridgePath){
		Path brif = bridgePath.resolve("brif");
		if (!Files.isDirectory(brif)) {
			return false;
		}
		try (Stream<Path> slaves = Files.list(brif)) {
			return slaves.anyMatch(slave -> Files.exists(
					SYS_CLASS_NET.resolve(slave.getFileName()).resolve("device")));
		} catch (Exception e) {
			return false;
		}
	}

	private static int readIntQuietly(Path file){
		try {
			return Integer.parseInt(Files.readString(file).trim());
		} catch (Exception e) {
			return -1;
		}
	}
}

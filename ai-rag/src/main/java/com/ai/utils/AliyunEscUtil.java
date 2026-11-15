package com.ai.utils;

import com.ai.constant.ApplicationConstant;
import com.jcraft.jsch.ChannelSftp;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.Session;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.UUID;

/**
 * @Author LiYuanYuan
 * @Description: TODO
 * @Version 1.0
 */
@Slf4j
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "aliyun.esc")
public class AliyunEscUtil {
    private String uploadPath;
    private String downloadPath;
    private String username;
    private String password;
    private int port;
    private String host;

//    @Autowired
//    private AliyunProperties aliyun;

    /**
     * 上传文件到ECS
     * @param file 上传文件
     * @throws Exception
     */
    public String uploadToEcs(MultipartFile file) throws Exception {
        if (file.isEmpty()) {
            return null;
        }
        // 连接 ECS
        log.info("ECS SFTP 连接目标：{}@{}:{}，uploadPath={}，密码长度={}",
                username, host, port, uploadPath, password == null ? 0 : password.length());
        if (password == null || password.isBlank()) {
            throw new IllegalStateException("ECS SFTP 密码未配置，请检查 Nacos 中 aliyun.esc.password");
        }
        JSch jsch = new JSch();
        Session session = jsch.getSession(username, host, port);
        session.setPassword(password);

        // 跳过首次连接的 host key 检查
        java.util.Properties config = new java.util.Properties();
        config.put("StrictHostKeyChecking", "no");
        session.setConfig(config);
        try {
            session.connect();
        } catch (com.jcraft.jsch.JSchException e) {
            if ("Auth fail".equals(e.getMessage())) {
                throw new IllegalStateException("ECS SFTP 认证失败（username=" + username + "），请核对 aliyun.esc.username 与 password 是否为主机真实账号密码", e);
            }
            throw e;
        }

        // 打开 SFTP 通道
        ChannelSftp channel = (ChannelSftp) session.openChannel("sftp");
        channel.connect();

        String remoteFilePath = null;
        try {
            //获取文件类型 并添加到随机文件名中
            String fileType = file.getOriginalFilename().split("\\.")[1];
            String targetFileName = UUID.randomUUID().toString() + "." + fileType;

            // uploadPath 校验：未配置时默认落到 /tmp 下，避免拼出 "null/..." 路径
            if (uploadPath == null || uploadPath.isBlank()) {
                uploadPath = "/root/uploadfiles/ai-project-2026";
                log.warn("aliyun.esc.upload-path 未配置，使用默认值: {}", uploadPath);
            }
            remoteFilePath = uploadPath + "/" + targetFileName;

            // 确保远端上传目录存在（ChannelSftp.put 不会自动创建父目录）
            ensureRemoteDir(channel, uploadPath);

            // 读取文件输入流 无论是否成功上传都要关闭
            try (InputStream inputStream = file.getInputStream()) {
                // 上传文件到 SFTP 服务器
                channel.put(inputStream, remoteFilePath, ChannelSftp.OVERWRITE);
            }
        } finally {
            // 关闭 SFTP 通道
            if (channel.isConnected()) {
                channel.disconnect();
            }
            // 关闭会话
            if (session.isConnected()) {
                session.disconnect();
            }
        }
        return remoteFilePath;
    }

    public void download(String url) throws IOException, InterruptedException {
        // 下载文件到配置的目录（容器内默认使用系统临时目录，避免依赖宿主机路径）
        Path downloadDir = Path.of(downloadPath == null || downloadPath.isBlank()
                ? System.getProperty("java.io.tmpdir") : downloadPath);
        Files.createDirectories(downloadDir);
        Path outputPath = downloadDir.resolve("download-" + UUID.randomUUID() + ".tmp");

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15)) // 设置连接超时
                .build();
        String fileUrl = ApplicationConstant.HTTP + host + ApplicationConstant.COLON +
                ApplicationConstant.SLASH + port + ApplicationConstant.SLASH + url;
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(fileUrl))
                .timeout(Duration.ofSeconds(30)) // 设置请求超时
                .GET()
                .build();

        // 直接将响应写入本地文件
        HttpResponse<Path> response = client.send(request, HttpResponse.BodyHandlers.ofFile(outputPath));

        if (response.statusCode() == 200) {
           log.info("文件下载成功，保存至:{}", outputPath.toAbsolutePath());
        } else {
            log.error("下载失败，HTTP 状态码:{}", response.statusCode());
        }
    }

    /**
     * 递归确保远端目录存在（等价于 mkdir -p）
     */
    private void ensureRemoteDir(ChannelSftp channel, String dir) {
        if (dir == null || dir.isEmpty()) return;
        try {
            channel.stat(dir);
            return; // 已存在
        } catch (Exception ignored) {
            // 目录不存在，逐级创建
        }
        try {
            // 先尝试创建父目录
            int idx = dir.lastIndexOf('/');
            if (idx > 0) {
                ensureRemoteDir(channel, dir.substring(0, idx));
            }
            channel.mkdir(dir);
            log.info("远端目录已创建: {}", dir);
        } catch (Exception e) {
            log.warn("创建远端目录失败（可能已被并发创建） dir={}, err={}", dir, e.getMessage());
        }
    }

    /**
     * 删除ECS上的文件
     * @param filePath 文件路径
     */
    public void delete(String filePath) {
        JSch jsch = new JSch();
        Session session = null;
        ChannelSftp channel = null;
        try {
            session = jsch.getSession(username, host, port);
            session.setPassword(password);
            java.util.Properties config = new java.util.Properties();
            config.put("StrictHostKeyChecking", "no");
            session.setConfig(config);
            session.connect();
            channel = (ChannelSftp) session.openChannel("sftp");
            channel.connect();
            channel.rm(filePath);
            log.info("删除文件成功:{}", filePath);
        } catch (Exception e) {
            log.error("删除文件失败:{}", filePath, e);
        } finally {
            if (channel != null && channel.isConnected()) {
                channel.disconnect();
            }
            if (session != null && session.isConnected()) {
                session.disconnect();
            }
        }
    }
}

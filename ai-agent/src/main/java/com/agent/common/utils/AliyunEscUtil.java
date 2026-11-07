package com.agent.common.utils;

import com.ai.constant.ApplicationConstant;
import com.ai.enums.ErrorTypeEnum;
import com.ai.utils.BusinessException;
import com.jcraft.jsch.*;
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
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.Vector;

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
    private String username;
    private String password;
    private int port;
    private String host;

    /**
     * 上传文件到ECS
     * @param file 上传文件
     * @throws Exception
     */
    public String uploadToEcs(MultipartFile file,String uploadDir,boolean isRandomFileNane) throws Exception {
        if (file == null || file.isEmpty()) {
            return null;
        }
        if (null != uploadDir && !uploadDir.isEmpty()) {
            uploadPath = uploadDir;
        }
        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || originalFilename.trim().isEmpty()) {
            originalFilename = "unnamed_file_" + UUID.randomUUID();
        }

        String fileName;
        if (isRandomFileNane) {
            // 安全获取后缀名，防止无后缀文件导致数组越界
            String fileType = "";
            // . 出现的位置 从后往前数
            int dotIndex = originalFilename.lastIndexOf(".");
            if (dotIndex > 0 && dotIndex < originalFilename.length() - 1) {
                fileType = originalFilename.substring(dotIndex); // 包含点号，如 ".jpg"
            }
            fileName = UUID.randomUUID().toString().replace("-", "") + fileType;
        } else {
            fileName = originalFilename;
        }
        String remoteFilePath = uploadPath + "/" + fileName;
        log.info("上传文件到ECS: {}", remoteFilePath);

        // 建立 SFTP 连接
        JSch jsch = new JSch();
        Session session = jsch.getSession(username, host, port);
        session.setPassword(password);

        // 跳过首次连接的 host key 检查
        java.util.Properties config = new java.util.Properties();
        config.put("StrictHostKeyChecking", "no");
        session.setConfig(config);
        session.connect();

        // 打开 SFTP 通道
        ChannelSftp channel = (ChannelSftp) session.openChannel("sftp");
        channel.connect();

        try {
            // 递归创建远程目录
            createDirectories(channel, uploadPath);

            // 上传文件到 SFTP 服务器
            try (InputStream inputStream = file.getInputStream()) {
                channel.put(inputStream, remoteFilePath, ChannelSftp.OVERWRITE);
            }
        } catch (Exception e){
            log.error("文件上传失败: {}", remoteFilePath, e);
            throw new BusinessException(ErrorTypeEnum.FILE_UPLOAD_ERROR);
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

    /**
     * 下载Esc上的文件
     * @param url
     * @throws IOException
     * @throws InterruptedException
     */
    public void download(String url) throws IOException, InterruptedException {
        // 下载文件
        Path outputPath = Path.of("/Users/liyuan/Downloads");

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
     * 删除ECS上的文件
     * @param filePath 文件路径
     */
    public void deleteFile(String filePath) {
        // 1. 基础参数校验
        if (filePath == null || filePath.trim().isEmpty()) {
            throw new BusinessException(ErrorTypeEnum.DELETE_ERROR, "删除失败：文件路径不能为空");
        }

        JSch jsch = new JSch();
        Session session = null;
        ChannelSftp channel = null;
        try {
            // 2. 建立 SSH 会话
            session = jsch.getSession(username, host, port);
            session.setPassword(password);
            java.util.Properties config = new java.util.Properties();
            config.put("StrictHostKeyChecking", "no");
            session.setConfig(config);
            session.connect();

            // 3. 打开 SFTP 通道
            channel = (ChannelSftp) session.openChannel("sftp");
            channel.connect();

            // 4. 检查文件是否存在，不存在则直接返回，避免抛出底层异常
            try {
                SftpATTRS attrs = channel.lstat(filePath);
                // 如果路径存在但不是一个普通文件（例如是个目录），则拒绝删除
                if (attrs != null && !attrs.isReg()) {
                    throw new BusinessException(ErrorTypeEnum.DELETE_ERROR, "删除失败：指定路径不是普通文件");
                }
            } catch (SftpException e) {
                // lstat 抛出 SSH_FX_NO_SUCH_FILE 表示文件不存在，直接返回即可
                if (e.id == ChannelSftp.SSH_FX_NO_SUCH_FILE) {
                    log.warn("文件不存在，跳过删除: {}", filePath);
                    return;
                }
                throw e; // 其他 SFTP 异常继续向上抛
            }
            // 5. 执行删除操作
            channel.rm(filePath);
            log.info("删除文件成功: {}", filePath);


        } catch (Exception e) {
            log.error("删除文件失败:{}", filePath, e);
            throw new BusinessException(ErrorTypeEnum.FILE_DELETE_ERROR);
        } finally {
            if (channel != null && channel.isConnected()) {
                channel.disconnect();
            }
            if (session != null && session.isConnected()) {
                session.disconnect();
            }
        }
    }

    /**
     * 获取ECS上的文件目录
     * @param path
     * @return
     */
    public List<String> listFiles(String path) throws BusinessException{
        List<String> fileList = new ArrayList<>();
        JSch jsch = new JSch();
        Session session = null;
        ChannelSftp channel = null;

        try {
            // 1. 建立 SSH 会话
            session = jsch.getSession(username, host, port);
            session.setPassword(password);
            java.util.Properties config = new java.util.Properties();
            config.put("StrictHostKeyChecking", "no");
            session.setConfig(config);
            session.connect();

            // 2. 打开 SFTP 通道
            channel = (ChannelSftp) session.openChannel("sftp");
            channel.connect();

            // 3. 文件目录不存在时，创建目录
            try {
                SftpATTRS attrs = channel.lstat(path);
                // 如果路径存在但不是目录，可根据业务决定是否抛异常
                if (attrs != null && !attrs.isDir()) {
                    throw new BusinessException(ErrorTypeEnum.FILE_LIST_ERROR, "指定路径存在但不是目录: " + path);
                }
            } catch (SftpException e) {
                // lstat 抛出异常通常意味着路径不存在，尝试创建目录
                if (e.id == ChannelSftp.SSH_FX_NO_SUCH_FILE) {
                    createDirectories(channel, path); // 使用递归创建，防止父目录不存在报错
                } else {
                    throw e; // 其他SFTP异常直接抛出
                }
            }

            // 4. 列出目录下的所有文件和文件夹
            Vector<ChannelSftp.LsEntry> lsEntries = channel.ls(path);
            for (ChannelSftp.LsEntry lsEntry : lsEntries) {
                String filename = lsEntry.getFilename();
                // 过滤掉当前目录和上级目录
                if (!".".equals(filename) && !"..".equals(filename)) {
                    fileList.add(filename);
                }
            }

        } catch (Exception e) {
            log.error("获取目录失败:{}", path, e);
            throw new BusinessException(ErrorTypeEnum.FILE_LIST_ERROR, "获取目录列表失败");
        } finally {
            if (channel != null && channel.isConnected()) {
                channel.disconnect();
            }
            if (session != null && session.isConnected()) {
                session.disconnect();
            }
        }
        return fileList;
    }

    /**
     * 递归创建远程目录
     */
    private void createDirectories(ChannelSftp channel, String path) throws SftpException {
        String[] parts = path.split("/");
        StringBuilder currentPath = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            currentPath.append("/").append(part);
            try {
                SftpATTRS attrs = channel.lstat(currentPath.toString());
                if (attrs == null || !attrs.isDir()) {
                    channel.mkdir(currentPath.toString());
                }
            } catch (SftpException e) {
                if (e.id == ChannelSftp.SSH_FX_NO_SUCH_FILE) {
                    channel.mkdir(currentPath.toString());
                } else {
                    throw e;
                }
            }
        }
    }
}

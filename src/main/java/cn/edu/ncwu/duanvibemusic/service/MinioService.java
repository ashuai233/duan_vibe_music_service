package cn.edu.ncwu.duanvibemusic.service;

import org.springframework.web.multipart.MultipartFile;

public interface MinioService {

    /**
     * 上传文件到 Minio
     *
     * @param file   文件
     * @param folder 文件夹
     * @return 可访问的 URL
     */
    String uploadFile(MultipartFile file, String folder);

    /**
     * 删除文件
     *
     * @param fileUrl 文件 URL
     */
    void deleteFile(String fileUrl);

}

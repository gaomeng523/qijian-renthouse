package com.meng.mengfileservice.service;

import com.meng.mengfileservice.domain.dto.FileDTO;
import com.meng.mengfileservice.domain.dto.SignDTO;
import org.springframework.web.multipart.MultipartFile;

public interface IFileService {
    FileDTO upload(MultipartFile file);

    SignDTO getSign();
}

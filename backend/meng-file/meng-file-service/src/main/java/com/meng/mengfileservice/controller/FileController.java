package com.meng.mengfileservice.controller;

import com.meng.mengcommoncore.utils.BeanCopyUtil;
import com.meng.mengcommondomain.domain.R;
import com.meng.mengfileservice.domain.dto.FileDTO;
import com.meng.mengfileservice.domain.dto.SignDTO;
import com.meng.mengfileservice.domain.vo.FileVO;
import com.meng.mengfileservice.domain.vo.SignVO;
import com.meng.mengfileservice.service.IFileService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Slf4j
public class FileController {

    @Autowired
    private IFileService fileService;

    @PostMapping("/upload")
    public R<FileVO> upload(MultipartFile file) {
        FileDTO fileDTO = fileService.upload(file);
        FileVO fileVO = new FileVO();
        BeanCopyUtil.copyProperties(fileDTO, fileVO);
        return R.ok(fileVO);
    }

    @GetMapping("/sign")
    public R<SignVO> getSign() {
        SignDTO signDTO = fileService.getSign();
        SignVO signVO = new SignVO();
        BeanCopyUtil.copyProperties(signDTO, signVO);
        return R.ok(signVO);
    }
}

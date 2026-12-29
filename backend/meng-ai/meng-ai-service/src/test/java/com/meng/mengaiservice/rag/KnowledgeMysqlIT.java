package com.meng.mengaiservice.rag;

import com.meng.mengaiservice.rag.domain.dto.KnowledgeSaveDTO;
import com.meng.mengaiservice.rag.service.IHybridRetrievalService;
import com.meng.mengaiservice.rag.service.IKnowledgeService;
import com.meng.mengcommoncore.utils.StringUtil;
import com.meng.mengcommondomain.domain.dto.BasePageReqDTO;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.mengcommonsecurity.domain.dto.LoginUserDTO;
import com.meng.mengcommonsecurity.service.TokenService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

/** 显式指定隔离 MySQL 空库端口时才运行，使用专用测试库。 */
@EnabledIfSystemProperty(named = "ai.test.mysql.port", matches = "[1-9][0-9]{4}")
@EnabledIfSystemProperty(named = "ai.test.redis.port", matches = "[1-9][0-9]{4}")
@SpringBootTest(properties = {
        "spring.data.redis.host=127.0.0.1", "spring.data.redis.port=${ai.test.redis.port}",
        "spring.cloud.nacos.config.enabled=false", "spring.cloud.nacos.discovery.enabled=false",
        "spring.cloud.discovery.enabled=false", "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.datasource.url=jdbc:mysql://127.0.0.1:${ai.test.mysql.port}/renthousejava_dev",
        "spring.datasource.username=root", "spring.datasource.password=",
        "ai.dashscope.api-key=", "ai.qdrant.rest-port=1"
})
@AutoConfigureMockMvc
class KnowledgeMysqlIT {

    @Resource
    private IKnowledgeService knowledge;

    @Resource
    private IHybridRetrievalService retrieval;

    @Resource
    private MockMvc mvc;

    @MockBean
    private TokenService tokens;

    @Test
    void servletHealthAndAdminBoundary() throws Exception {
        assertThat(StringUtil.isMatch("/**/nologin/**", "/ai/nologin/health")).isTrue();
        mvc.perform(get("/nologin/health")).andExpect(jsonPath("$.data.status").value("DEGRADED"));
        LoginUserDTO user = new LoginUserDTO();
        user.setUserId(1L);
        user.setUserFrom("app");
        when(tokens.getLoginUser(any(HttpServletRequest.class))).thenReturn(user);
        mvc.perform(get("/admin/knowledge/list")).andExpect(jsonPath("$.code").value(403000));
        user.setUserFrom("sys");
        mvc.perform(get("/admin/knowledge/list")).andExpect(jsonPath("$.code").value(200000));
    }

    @Test
    void isolatedSeedEditDisableDelete() {
        assertThat(knowledge.list(new BasePageReqDTO()).getTotals()).isZero();
        assertThat(knowledge.initialize()).isEqualTo(4);
        assertThat(knowledge.initialize()).isZero();
        var docs = knowledge.list(new BasePageReqDTO()).getList();
        assertThat(docs).hasSize(4);
        assertThat(retrieval.retrieve("提前退租违约金", 4).getHits().get(0).getSectionPath()).contains("提前退租");
        docs.forEach(doc -> knowledge.delete(doc.getId()));
    }

    @Test
    void keywordOnlyCrud() {
        KnowledgeSaveDTO req = new KnowledgeSaveDTO();
        req.setTitle("验收");
        req.setMarkdownContent("## 维修\n空调自然损坏由谁维修");
        req.setId(knowledge.save(req));
        var result = retrieval.retrieve("空调坏了谁维修", 4);
        assertThat(result.isDenseAvailable()).isFalse();
        assertThat(result.getHits()).anyMatch(hit -> hit.getDocId().equals(req.getId()) && hit.isKeywordHit());
        req.setStatus(0);
        knowledge.save(req);
        assertThat(retrieval.retrieve("自然损坏", 4).getHits()).noneMatch(hit -> hit.getDocId().equals(req.getId()));
        knowledge.delete(req.getId());
        assertThatThrownBy(() -> knowledge.delete(req.getId())).isInstanceOf(ServiceException.class);
    }
}

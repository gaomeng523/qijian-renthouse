package com.meng.mengaiservice.rag.chunker;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** 标题继承、滑窗边界与空正文测试。 */
class MarkdownHierarchyChunkerTest {

    private final MarkdownHierarchyChunker chunker = new MarkdownHierarchyChunker();

    @Test
    void inheritsAndClearsPaths() {
        var result = chunker.split("合同", "序言\r\n# 押金\n## 退租\n### 提前\n违约金\n## 到期\n交接\n# 租金\n付款");
        assertThat(result).extracting(MarkdownHierarchyChunker.Slice::sectionPath)
                .containsExactly("合同", "押金 > 退租 > 提前", "押金 > 到期", "租金");
        assertThat(chunker.split("示例", "# 目录\n## 空\n")).isEmpty();
    }

    @Test
    void respectsParagraphsAndOverlapsLongText() {
        var parts = chunker.split("退租", "甲".repeat(300) + "\n\n" + "乙".repeat(900));
        assertThat(parts.get(0).content()).hasSize(300);
        assertThat(parts.get(1).content()).startsWith("甲".repeat(80) + "\n\n乙");
        assertThat(parts).allMatch(slice -> slice.content().length() <= 480);
        assertThat(parts.get(parts.size() - 1).content()).endsWith("乙");
    }

    @Test
    void ignoresHeadingsInCodeBlocks() {
        var result = chunker.split("说明", "# 合同\n~~~\n# 示例\n~~~\n条款");
        assertThat(result).hasSize(1);
        assertThat(result.get(0).content()).contains("# 示例");
    }
}

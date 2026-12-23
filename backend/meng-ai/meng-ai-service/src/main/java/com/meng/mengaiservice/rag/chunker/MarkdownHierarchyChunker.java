package com.meng.mengaiservice.rag.chunker;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * RAG 入库的第一道工序，将 Markdown 拆成能独立检索、能追溯章节的正文窗口。
 * 固定字数硬切容易让后半段丢掉主语，也可能把下一节的规则拼进上一节。
 * <p>遇到一至三级标题就结清正文，物理隔离各节的缓冲内容。每片继承三级标题树中
 * 当前分支的路径，供入库时补回主语。滑窗只在同一节内重叠，优先沿段落空行切分。
 */
@Component
public class MarkdownHierarchyChunker {

    // 第一组的 # 数量决定层级，第二组取标题文字。四级及更深标题留在正文中。
    private static final Pattern HEADING = Pattern.compile("^ {0,3}(#{1,3})[ \\t]+(.+)$");
    private static final int SIZE = 480;
    // 超长章节下一窗回看 80 个 UTF-16 代码单元，给跨切点的句子保留上下文。
    private static final int OVERLAP = 80;

    /**
     * Java 16 起正式支持的 record 自动生成构造器和同名访问器，调用方式为
     * {@code slice.sectionPath()} 和 {@code slice.content()}，没有 get 前缀。
     * 组件字段为 final，这里两个值又都是不可变的 String，因此切片创建后内容固定。
     */
    public record Slice(String sectionPath, String content) {
    }

    /** 按原文顺序生成非空切片，无标题时以文档标题作为路径。 */
    public List<Slice> split(String title, String markdown) {
        // 1. 标题切换时先保存上一章节，再清理旧的子标题
        List<Slice> result = new ArrayList<>();
        // 下标 0、1、2 分别保存当前一级、二级、三级标题，只需记住从根到当前节的一条路径。
        String[] headings = new String[3];
        StringBuilder body = new StringBuilder();
        String fence = null;
        // 正则 \R 将 \r\n 作为整体，也识别 \n 和 \r，行尾不会残留 \r。负数 limit（-1）保留末尾空行。
        for (String line : markdown.split("\\R", -1)) {
            String trimmed = line.stripLeading();
            Matcher heading = HEADING.matcher(line);
            if (fence == null && heading.matches()) {
                // 必须先用旧路径输出并清空正文，再写新标题。否则上一节末窗会被挂到新标题下。
                flush(result, path(title, headings), body);
                int level = heading.group(1).length();
                headings[level - 1] = heading.group(2).strip();
                // fill 的区间左闭右开。二级标题写入下标 1 后，从 2 开始清空，避免继承上一支的三级标题。
                Arrays.fill(headings, level, headings.length, null);
                continue;
            }

            // 2. 忽略代码块内的伪标题
            // 记录开头的三个反引号或波浪号，遇到相同前缀才退出围栏。内部的 # 行照常写入正文。
            if (fence != null && trimmed.startsWith(fence)) {
                fence = null;
            } else if (fence == null && (trimmed.startsWith("```") || trimmed.startsWith("~~~"))) {
                fence = trimmed.substring(0, 3);
            }
            body.append(line).append('\n');
        }
        // 3. 文件末尾没有下一个标题触发切分，需主动输出最后一节。
        flush(result, path(title, headings), body);
        return result;
    }

    private String path(String title, String[] headings) {
        List<String> parts = new ArrayList<>();
        for (String heading : headings) {
            if (heading != null && !heading.isBlank()) {
                parts.add(heading);
            }
        }
        String path = parts.isEmpty() ? title : String.join(" > ", parts);
        // 适配 varchar(255)。先数 Unicode 码点，再把第 255 个码点之后的位置换算为 substring 所需的 char 下标。
        return path.codePointCount(0, path.length()) <= 255 ? path : path.substring(0, path.offsetByCodePoints(0, 255));
    }

    private void flush(List<Slice> result, String path, StringBuilder body) {
        String text = body.toString().strip();
        // text 已是独立快照。立即清空共享缓冲区，下一节不会读到本节的重叠区。
        body.setLength(0);
        int start = 0;
        while (start < text.length()) {
            // 1. 优先选择窗口后半段的段落边界
            int end = text.length();
            if (end - start > SIZE) {
                end = start + SIZE;
                // end 是排他上界。若最后一个 char 是高代理，回退一位，让占两个 char 的 Emoji 或生僻字完整留到下一窗。
                if (Character.isHighSurrogate(text.charAt(end - 1))) {
                    end--;
                }
                // 从 end 向前找最近的连续换行。只接受后半窗的空行，避免为迁就段落切出过短的小片。
                int boundary = text.lastIndexOf("\n\n", end);
                if (boundary > start + SIZE / 2) {
                    end = boundary;
                }
            }
            String part = text.substring(start, end).strip();
            if (!part.isEmpty()) {
                result.add(new Slice(path, part));
            }
            if (end == text.length()) {
                break;
            }
            // 2. 保留尾部上下文，避免截断代理对
            start = end - OVERLAP;
            // 起点恰好落在低代理时，向前补回配对的高代理。此时实际回看量会多一个 char。
            if (Character.isLowSurrogate(text.charAt(start))) {
                start--;
            }
        }
    }
}

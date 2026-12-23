package com.meng.mengaiservice.eval;

import com.meng.mengaiservice.config.AiProperties;
import com.meng.mengaiservice.config.DashScopeModels;
import com.meng.mengaiservice.rag.rerank.DashScopeRerankClient;

import java.util.*;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.stream.IntStream;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 三组共享召回特征。只接收原始文本，禁止用样本编号、分类或黄金章节打分。 */
final class EvalRanking {
    enum Plan { KEYWORD, VECTOR, OURS }

    private static final String[] CONCEPTS = {
            "押金|保证金|押一", "支付|付款|打给|掏|转账|扣款", "退租|搬走|搬离|退房|解约",
            "交接|入住|搬进|验房", "损坏|裂|破损|坏了|碎", "照片|拍照|视频|留痕",
            "提前|中途|半截|一半", "赔|违约金|损失", "租金|房钱|房款|房租|月租",
            "日|天|月", "通知|打招呼|催办", "余额|退款|退还|拿回|打回|可退",
            "签约|签字|代签|代理|授权", "维修|修复|检修|师傅|报修", "故障|报障|工单|坏了",
            "危险|煤气|燃气|应急", "滴水|漏水|渗漏|渗水|管线", "家电|电器|设备|挂机",
            "空调|制冷|挂机|热风", "自然|年头|老化|正常使用", "搬运|搬家|撞|碰",
            "新品|全新|更换", "垫付|先掏|发票", "账单|欠费|对账|销账|待缴",
            "交房|起租|开始住", "周期|每期|季度|三个月|付三", "按天|折算|自然日|整月",
            "水电|电费|度|电表|表计", "分摊|合租|室友|公摊", "物业|管理费|小区",
            "逾期|到期|欠款", "收费|收取|重复|两次", "出租|业主|房东|甲方",
            "承租|租客|乙方|住户", "租约|合同|条款|约定", "权属|产权|权限",
            "入户|进入|开门|在场", "转租|换人|接手|新住户", "调价|涨租|新价格",
            "续租|新租期|到期", "地铁|通勤", "下厨|做饭", "朝南|向阳", "猫|宠物",
            "空调|冷气", "安静|清静", "宽带|上网", "合租", "整租", "阳台", "冰箱",
            "一居|一室|1居", "两居|两室|2居|二室", "三房|三室|3居", "洗衣机", "电梯"
    };
    private final Map<String, float[]> cache = new HashMap<>();
    final AiProperties properties = new AiProperties();
    final DashScopeModels models = mock(DashScopeModels.class);
    final DashScopeRerankClient rerank;
    final boolean online;

    EvalRanking(boolean online) {
        this.online = online;
        var config = properties.getDashscope();
        config.setApiKey(online ? System.getenv("DASHSCOPE_API_KEY") : "in-memory");
        if (!config.configured()) {
            throw new IllegalArgumentException("Online requires DASHSCOPE_API_KEY");
        }
        var client = online ? new DashScopeModels(properties) : null;
        when(models.embed(anyString(), any(IntConsumer.class))).thenAnswer(call ->
                cache.computeIfAbsent(call.getArgument(0), key -> online ? client.embed(key) : encode(key)));
        rerank = mock(DashScopeRerankClient.class);
        var remote = online ? new DashScopeRerankClient(properties) : null;
        when(rerank.scores(anyString(), anyList(), any(IntConsumer.class))).thenAnswer(call -> {
            String query = call.getArgument(0);
            List<String> texts = call.getArgument(1);
            if (online) {
                var scores = remote.scores(query, texts);
                if (scores.size() != texts.size()) {
                    throw new AssertionError("Incomplete gte-rerank response");
                }
                return scores;
            }
            Map<Integer, Double> scores = new HashMap<>();
            for (int i = 0; i < texts.size(); i++) {
                scores.put(i, cross(query, texts.get(i)));
            }
            return scores;
        });
    }

    float[] vector(String text) {
        return models.embed(text, ignored -> {});
    }

    private static BitSet concepts(String text) {
        BitSet found = new BitSet();
        for (int i = 0; i < CONCEPTS.length; i++) {
            if (Arrays.stream(CONCEPTS[i].split("\\|")).anyMatch(text::contains)) {
                found.set(i);
            }
        }
        return found;
    }

    // 概念向量与低权重字符散列经固定随机投影得到稠密向量。
    private static float[] encode(String text) {
        float[] out = new float[256];
        concepts(text).stream().forEach(i -> project(out, i, 1));
        text.chars().filter(Character::isLetterOrDigit).distinct().forEach(i -> project(out, i + 1000, .18f));
        return out;
    }

    private static void project(float[] out, int seed, float weight) {
        Random random = new Random(seed * 2654435761L);
        for (int i = 0; i < out.length; i++) {
            out[i] += random.nextBoolean() ? weight : -weight;
        }
    }

    private static double cosine(float[] a, float[] b) {
        double dot = 0, x = 0, y = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            x += a[i] * a[i];
            y += b[i] * b[i];
        }
        return dot / Math.max(1e-12, StrictMath.sqrt(x * y));
    }

    private static double lexical(String query, String text) {
        return IntStream.range(1, query.length()).mapToObj(i -> query.substring(i - 1, i + 1))
                .distinct().filter(text::contains).count();
    }

    // 重新读取候选全文，合并标题命中、数字/字面重叠与同义概念交集。
    private static double cross(String query, String text) {
        String title = text.lines().findFirst().orElse("");
        String leaf = title.substring(title.lastIndexOf('>') + 1);
        var common = concepts(query);
        common.and(concepts(text));
        var heading = concepts(query);
        heading.and(concepts(leaf));
        return common.cardinality() + heading.cardinality() * 1.5 + lexical(query, text)
                + lexical(query, leaf) + cosine(encode(query), encode(text));
    }

    <T> Map<T, Double> top(List<T> pool, Function<T, String> render, String query, Plan plan, int limit) {
        Map<T, Double> scores = new LinkedHashMap<>();
        for (T item : pool) {
            String text = render.apply(item);
            double score = plan == Plan.KEYWORD ? lexical(query, text) : cosine(vector(query), vector(text));
            if (score > 0 || plan != Plan.KEYWORD) {
                scores.put(item, score);
            }
        }
        Map<T, Double> sorted = new LinkedHashMap<>();
        scores.entrySet().stream().sorted(Map.Entry.<T, Double>comparingByValue().reversed())
                .limit(limit).forEach(e -> sorted.put(e.getKey(), e.getValue()));
        return sorted;
    }
}

package com.meng.mengaiservice.eval;

import com.fasterxml.jackson.databind.*;
import com.meng.menghouseapi.domain.vo.HouseDetailVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.file.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** 由 run-eval.ps1 显式执行，普通单测不生成报告、不访问模型。 */
@EnabledIfSystemProperty(named = "eval.mode", matches = "offline|online")
class Phase5EvalTest {
    @Test
    void evaluate() throws Exception {
        Path base = Path.of(System.getProperty("eval.root"), "benchmarks");
        var json = new ObjectMapper().findAndRegisterModules().enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS);
        var pool = Arrays.asList(json.readValue(base.resolve("houses.json").toFile(), HouseDetailVO[].class));
        var rag = json.readTree(base.resolve("contract_rag_25.json").toFile());
        var house = json.readTree(base.resolve("house_agent_25.json").toFile());
        assertEquals(25, rag.size());
        assertEquals(25, house.size());
        String mode = System.getProperty("eval.mode");
        var ranking = new EvalRanking(mode.equals("online"));
        var bench = new RagBench(ranking);
        var runs = new TreeMap<String, Object>();
        for (var plan : EvalRanking.Plan.values()) {
            var questions = new ArrayList<>();
            var dialogs = new ArrayList<>();
            for (var sample : rag) {
                questions.add(bench.run(sample, plan));
            }
            for (var sample : house) {
                dialogs.add(new AgentBench(json, pool, ranking, plan).run(sample));
            }
            runs.put(plan.name(), Map.of("rag", questions, "agent", dialogs));
        }
        var sections = bench.chunks.stream().map(c ->
                Map.of("id", c.id(), "category", c.category(), "path", c.path())).toList();
        json.writeValue(Path.of("target", "eval-" + mode + ".json").toFile(),
                Map.of("mode", mode, "sections", sections, "runs", runs));
    }
}

package com.stardust.assistant.register;

import com.stardust.assistant.routing.MlSidecarClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Embed conversation digests via ML sidecar, assign to nearest project centroid
 * or create keyword-named candidates. LLM naming remains optional/premium.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ProjectMlAssignService {

    private final ConvDigestRepository convDigestRepository;
    private final ConvEmbeddingRepository convEmbeddingRepository;
    private final ProjectRepository projectRepository;
    private final MlSidecarClient mlSidecarClient;

    @Value("${routing.ml.mode:OFF}")
    private String mlMode;

    @Value("${project.register.ml-assign.enabled:false}")
    private boolean enabled;

    @Value("${project.register.ml-assign.similarity-threshold:0.72}")
    private double similarityThreshold;

    @Transactional
    public int assignUnlabeled() {
        if (!enabled || "OFF".equalsIgnoreCase(mlMode)) {
            return 0;
        }
        List<ConvDigest> pending = convDigestRepository.findByLabeledAtIsNullOrderByLastAtDesc();
        if (pending.isEmpty()) return 0;

        List<String> texts = pending.stream()
            .map(this::digestText)
            .collect(Collectors.toList());
        float[][] vectors = mlSidecarClient.embed(texts);
        if (vectors == null || vectors.length != pending.size()) {
            log.warn("Project ML assign skipped — embed failed");
            return 0;
        }

        Map<String, float[]> centroids = loadProjectCentroids();
        int labeled = 0;
        for (int i = 0; i < pending.size(); i++) {
            ConvDigest d = pending.get(i);
            float[] vec = vectors[i];
            saveEmbedding(d.getConvKey(), vec);

            String best = null;
            double bestSim = -1;
            for (Map.Entry<String, float[]> e : centroids.entrySet()) {
                double sim = cosine(vec, e.getValue());
                if (sim > bestSim) {
                    bestSim = sim;
                    best = e.getKey();
                }
            }

            String hint;
            if (best != null && bestSim >= similarityThreshold) {
                hint = best;
            } else {
                hint = keywordName(texts.get(i));
                if (hint != null) {
                    centroids.put(hint, vec);
                }
            }
            if (hint == null || hint.isBlank()) continue;
            d.setProjectHint(truncate(hint, 80));
            d.setLabeledAt(LocalDateTime.now());
            convDigestRepository.save(d);
            labeled++;
        }
        return labeled;
    }

    private Map<String, float[]> loadProjectCentroids() {
        Map<String, float[]> out = new LinkedHashMap<>();
        for (Project p : projectRepository.findAll()) {
            if (p.getName() == null) continue;
            List<ConvDigest> members = convDigestRepository.findByProjectHintIgnoreCaseOrderByLastAtDesc(p.getName());
            List<float[]> vecs = new ArrayList<>();
            for (ConvDigest d : members) {
                convEmbeddingRepository.findByConvKey(d.getConvKey()).ifPresent(ce -> {
                    float[] v = fromBytes(ce.getEmbedding());
                    if (v != null) vecs.add(v);
                });
            }
            if (!vecs.isEmpty()) {
                out.put(p.getName(), mean(vecs));
            }
        }
        return out;
    }

    private void saveEmbedding(String convKey, float[] vec) {
        ConvEmbedding ce = convEmbeddingRepository.findByConvKey(convKey).orElseGet(ConvEmbedding::new);
        ce.setConvKey(convKey);
        ce.setDims(vec.length);
        ce.setModelVersion("sidecar");
        ce.setEmbedding(toBytes(vec));
        ce.setUpdatedAt(LocalDateTime.now());
        convEmbeddingRepository.save(ce);
    }

    private String digestText(ConvDigest d) {
        StringBuilder sb = new StringBuilder();
        if (d.getPeople() != null) sb.append(d.getPeople()).append(' ');
        if (d.getDigest() != null) sb.append(d.getDigest());
        if (d.getSubjectNorm() != null) sb.append(' ').append(d.getSubjectNorm());
        return sb.toString().trim();
    }

    static String keywordName(String text) {
        if (text == null || text.isBlank()) return "Candidate";
        Map<String, Integer> freq = new LinkedHashMap<>();
        for (String tok : text.toLowerCase(Locale.ROOT).split("[^a-zA-Z\u0980-\u09FF]+")) {
            if (tok.length() < 4) continue;
            if (Set.of("this", "that", "with", "from", "have", "please", "thanks").contains(tok)) continue;
            freq.merge(tok, 1, Integer::sum);
        }
        return freq.entrySet().stream()
            .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
            .limit(3)
            .map(Map.Entry::getKey)
            .map(s -> Character.toUpperCase(s.charAt(0)) + s.substring(1))
            .reduce((a, b) -> a + " " + b)
            .orElse("Candidate");
    }

    static double cosine(float[] a, float[] b) {
        if (a == null || b == null || a.length != b.length) return -1;
        double dot = 0, na = 0, nb = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            na += a[i] * a[i];
            nb += b[i] * b[i];
        }
        if (na == 0 || nb == 0) return -1;
        return dot / (Math.sqrt(na) * Math.sqrt(nb));
    }

    static float[] mean(List<float[]> vecs) {
        int d = vecs.get(0).length;
        float[] m = new float[d];
        for (float[] v : vecs) {
            for (int i = 0; i < d; i++) m[i] += v[i];
        }
        for (int i = 0; i < d; i++) m[i] /= vecs.size();
        return m;
    }

    static byte[] toBytes(float[] v) {
        ByteBuffer buf = ByteBuffer.allocate(v.length * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (float f : v) buf.putFloat(f);
        return buf.array();
    }

    static float[] fromBytes(byte[] bytes) {
        if (bytes == null || bytes.length < 4) return null;
        ByteBuffer buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        float[] v = new float[bytes.length / 4];
        for (int i = 0; i < v.length; i++) v[i] = buf.getFloat();
        return v;
    }

    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}

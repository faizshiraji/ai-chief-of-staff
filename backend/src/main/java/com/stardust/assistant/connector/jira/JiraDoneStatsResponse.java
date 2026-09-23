package com.stardust.assistant.connector.jira;

import lombok.Data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
public class JiraDoneStatsResponse {
    private String groupBy;
    private String from;
    private String to;
    private String project;
    private long totalDone;
    private boolean truncated;
    private List<Bucket> buckets = new ArrayList<>();
    private Map<String, Long> byProject = new LinkedHashMap<>();
    private List<UserSlice> byUser = new ArrayList<>();

    @Data
    public static class Bucket {
        private String label;
        private String key;
        private long count;

        public Bucket() {}

        public Bucket(String key, String label, long count) {
            this.key = key;
            this.label = label;
            this.count = count;
        }
    }

    @Data
    public static class UserSlice {
        private String name;
        private long done;
        private long open;
        private long total;

        public UserSlice() {}

        public UserSlice(String name, long done, long open) {
            this.name = name;
            this.done = done;
            this.open = open;
            this.total = done + open;
        }
    }
}

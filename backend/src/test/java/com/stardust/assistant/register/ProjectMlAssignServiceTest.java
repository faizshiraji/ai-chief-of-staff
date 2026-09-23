package com.stardust.assistant.register;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ProjectMlAssignServiceTest {

    @Test
    void keywordNamePicksFrequentTokens() {
        String name = ProjectMlAssignService.keywordName("invoice invoice budget budget budget payroll");
        assertTrue(name.toLowerCase().contains("budget"));
    }

    @Test
    void cosineIdenticalIsOne() {
        float[] a = {1f, 0f, 0f};
        assertEquals(1.0, ProjectMlAssignService.cosine(a, a), 1e-6);
    }

    @Test
    void bytesRoundTrip() {
        float[] a = {0.1f, -0.2f, 0.3f};
        float[] b = ProjectMlAssignService.fromBytes(ProjectMlAssignService.toBytes(a));
        assertArrayEquals(a, b, 1e-6f);
    }

    @Test
    void meanAverages() {
        float[] m = ProjectMlAssignService.mean(List.of(new float[]{0f, 2f}, new float[]{2f, 4f}));
        assertEquals(1f, m[0], 1e-6f);
        assertEquals(3f, m[1], 1e-6f);
    }
}

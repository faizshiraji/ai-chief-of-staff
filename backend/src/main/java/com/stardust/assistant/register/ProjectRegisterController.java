package com.stardust.assistant.register;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/register")
@RequiredArgsConstructor
public class ProjectRegisterController {

    private final ProjectRegisterService projectRegisterService;

    @GetMapping("/projects")
    public List<ProjectDto> projects(@RequestParam(required = false) Boolean uncertain) {
        return projectRegisterService.listProjects(uncertain);
    }

    @GetMapping("/sources")
    public List<ConvDigest> sources(@RequestParam String project) {
        return projectRegisterService.listSources(project);
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("enabled", projectRegisterService.isEnabled());
        body.put("projectCount", projectRegisterService.listProjects(null).size());
        return body;
    }

    @PostMapping("/rebuild")
    public Map<String, Object> rebuild() {
        Map<String, Object> result = projectRegisterService.rebuild();
        if (Boolean.FALSE.equals(result.get("enabled"))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, String.valueOf(result.get("message")));
        }
        return result;
    }

    @PostMapping("/projects/{id}/rename")
    public ProjectDto rename(@PathVariable Long id, @RequestParam String name) {
        return projectRegisterService.renameProject(id, name);
    }

    @PostMapping("/projects/merge")
    public ProjectDto merge(@RequestParam Long fromId, @RequestParam Long intoId) {
        return projectRegisterService.mergeProjects(fromId, intoId);
    }

    @PostMapping("/projects/{id}/priority")
    public ProjectDto priority(@PathVariable Long id, @RequestParam String priority) {
        return projectRegisterService.setPriority(id, priority);
    }
}

package com.stardust.assistant.register;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProjectRegisterService {

    private final ConversationBuilderService conversationBuilderService;
    private final ProjectLabelService projectLabelService;
    private final ProjectMlAssignService projectMlAssignService;
    private final ProjectPacketQuery projectPacketQuery;
    private final RegisterConsolidationService registerConsolidationService;
    private final ProjectRepository projectRepository;
    private final ConvDigestRepository convDigestRepository;
    private final RegisterRunRepository registerRunRepository;
    private final com.stardust.assistant.contact.ContactRepository contactRepository;
    private final com.stardust.assistant.feedback.AiFeedbackService feedbackService;

    @Value("${project.register.enabled:false}")
    private boolean enabled;

    @Value("${project.register.ml-assign.enabled:false}")
    private boolean mlAssignEnabled;

    public boolean isEnabled() {
        return enabled;
    }

    public Map<String, Object> runDaily() {
        Map<String, Object> result = new LinkedHashMap<>();
        if (!enabled) {
            result.put("enabled", false);
            result.put("message", "Project register is disabled (project.register.enabled=false)");
            return result;
        }
        int digests = conversationBuilderService.buildIncremental();
        int labeled = 0;
        if (mlAssignEnabled) {
            labeled = projectMlAssignService.assignUnlabeled();
        }
        if (labeled == 0) {
            labeled = projectLabelService.labelUnlabeled();
        }
        int projects = projectPacketQuery.applyMechanicalDates();
        RegisterRun run = new RegisterRun();
        run.setRunType("DAILY");
        run.setRunAt(LocalDateTime.now());
        run.setInputTokens(0);
        run.setOutputTokens(0);
        run.setCostUsd(BigDecimal.ZERO);
        registerRunRepository.save(run);
        result.put("enabled", true);
        result.put("digestsUpserted", digests);
        result.put("labeled", labeled);
        result.put("projectsUpdated", projects);
        result.put("message", "Daily register build complete");
        return result;
    }

    public Map<String, Object> runWeeklyConsolidation() {
        Map<String, Object> result = new LinkedHashMap<>();
        if (!enabled) {
            result.put("enabled", false);
            result.put("message", "Project register is disabled");
            return result;
        }
        RegisterRun run = registerConsolidationService.consolidate();
        result.put("enabled", true);
        result.put("runId", run.getId());
        result.put("model", run.getModel());
        result.put("inputTokens", run.getInputTokens());
        result.put("outputTokens", run.getOutputTokens());
        result.put("costUsd", run.getCostUsd());
        result.put("message", "Weekly consolidation complete");
        return result;
    }

    @Transactional
    public Map<String, Object> rebuild() {
        Map<String, Object> daily = runDaily();
        if (Boolean.FALSE.equals(daily.get("enabled"))) {
            return daily;
        }
        Map<String, Object> weekly = runWeeklyConsolidation();
        Map<String, Object> result = new LinkedHashMap<>(daily);
        result.put("consolidation", weekly);
        result.put("message", "Rebuild complete (daily + consolidation)");
        RegisterRun run = new RegisterRun();
        run.setRunType("REBUILD");
        run.setRunAt(LocalDateTime.now());
        registerRunRepository.save(run);
        return result;
    }

    public List<ProjectDto> listProjects(Boolean uncertainOnly) {
        List<Project> projects = Boolean.TRUE.equals(uncertainOnly)
            ? projectRepository.findByUncertainTrueOrderByNameAsc()
            : projectRepository.findAllByOrderByPriorityAscNameAsc();
        return projects.stream().map(this::toDto).toList();
    }

    public List<ConvDigest> listSources(String projectHint) {
        return convDigestRepository.findByProjectHintIgnoreCaseOrderByLastAtDesc(projectHint);
    }

    @Transactional
    public ProjectDto renameProject(Long id, String newName) {
        Project p = projectRepository.findById(id)
            .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND, "project not found"));
        String old = p.getName();
        p.setName(newName);
        projectRepository.save(p);
        feedbackService.recordFieldChange("PROJECT_RENAME", "PROJECT", id, "name", old, newName, null, null);
        return toDto(p);
    }

    @Transactional
    public ProjectDto mergeProjects(Long fromId, Long intoId) {
        Project from = projectRepository.findById(fromId)
            .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND, "from project not found"));
        Project into = projectRepository.findById(intoId)
            .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND, "into project not found"));
        for (ConvDigest d : convDigestRepository.findByProjectHintIgnoreCaseOrderByLastAtDesc(from.getName())) {
            d.setProjectHint(into.getName());
            convDigestRepository.save(d);
        }
        String aliases = into.getAliases() == null ? from.getName() : into.getAliases() + "," + from.getName();
        into.setAliases(aliases);
        projectRepository.save(into);
        projectRepository.delete(from);
        feedbackService.recordFieldChange("PROJECT_MERGE", "PROJECT", intoId, "merge_from",
            String.valueOf(fromId), String.valueOf(intoId), null, null);
        return toDto(into);
    }

    @Transactional
    public ProjectDto setPriority(Long id, String priority) {
        Project p = projectRepository.findById(id)
            .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND, "project not found"));
        String old = p.getPriority();
        p.setPriority(priority);
        projectRepository.save(p);
        feedbackService.recordFieldChange("PROJECT_PRIORITY", "PROJECT", id, "priority",
            old, priority, null, null);
        return toDto(p);
    }

    private ProjectDto toDto(Project p) {
        ProjectDto dto = new ProjectDto();
        dto.setId(p.getId());
        dto.setName(p.getName());
        dto.setAliases(p.getAliases());
        dto.setPriority(p.getPriority());
        dto.setStatus(p.getStatus());
        dto.setStartAt(p.getStartAt());
        dto.setLastUpdateAt(p.getLastUpdateAt());
        dto.setLastUpdate(p.getLastUpdate());
        dto.setNextAction(p.getNextAction());
        dto.setOwnerContactId(p.getOwnerContactId());
        if (p.getOwnerContactId() != null) {
            contactRepository.findById(p.getOwnerContactId())
                .map(com.stardust.assistant.contact.Contact::getName)
                .ifPresent(dto::setOwnerName);
        }
        dto.setJiraProjectKey(p.getJiraProjectKey());
        dto.setUncertain(p.isUncertain());
        dto.setReviewedAt(p.getReviewedAt());
        return dto;
    }
}

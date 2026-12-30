package com.bryan.portafolioBackend.config;

import com.bryan.portafolioBackend.model.Project;
import com.bryan.portafolioBackend.model.ProjectCategory;
import com.bryan.portafolioBackend.repository.ProjectRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

@Slf4j
@Component
@Profile("dev") // Solo con el uniforme dev
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true") // Y con el interruptor encendido
@RequiredArgsConstructor
public class ProjectSeeder implements ApplicationRunner {

    private static final String SEED_FILE = "seed/projects.json";

    private final ProjectRepository projectRepository;
    private final ObjectMapper objectMapper;

    @Override
    public void run(ApplicationArguments args) {
        long existing = projectRepository.count();
        if (existing > 0) {
            log.info("[SEED] Omitido: ya existen {} proyectos", existing);
            return;
        }

        // Primero se revisa todo; solo después se guarda
        List<Project> projects = readSeeds().stream().map(this::toProject).toList();
        projectRepository.saveAll(projects);
        log.info("[SEED] Insertados {} proyectos desde {}", projects.size(), SEED_FILE);
    }

    private List<ProjectSeed> readSeeds() {
        try (InputStream input = new ClassPathResource(SEED_FILE).getInputStream()) {
            return List.of(objectMapper.readValue(input, ProjectSeed[].class));
        } catch (IOException e) {
            throw new IllegalStateException("[SEED] No se pudo leer " + SEED_FILE + ": " + e.getMessage(), e);
        }
    }

    private Project toProject(ProjectSeed seed) {
        if (isBlank(seed.title()) || isBlank(seed.description())
                || seed.category() == null || seed.techStack() == null) {
            throw new IllegalStateException("[SEED] Proyecto incompleto en " + SEED_FILE
                    + " (title, description, category y techStack son obligatorios): " + seed);
        }

        Project project = new Project();
        project.setTitle(seed.title());
        project.setDescription(seed.description());
        project.setImageUrl(seed.imageUrl());
        project.setLiveUrl(seed.liveUrl());
        project.setGithubUrl(seed.githubUrl());
        project.setTechStack(seed.techStack());
        project.setCategory(seed.category());
        return project;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    record ProjectSeed(String title, String description, String imageUrl, String liveUrl,
                       String githubUrl, List<String> techStack, ProjectCategory category) {
    }
}
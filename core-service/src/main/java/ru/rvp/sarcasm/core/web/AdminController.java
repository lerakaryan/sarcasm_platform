package ru.rvp.sarcasm.core.web;

import java.util.List;

import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import ru.rvp.sarcasm.core.domain.DialogueFragment;
import ru.rvp.sarcasm.core.domain.FragmentStatus;
import ru.rvp.sarcasm.core.repository.DialogueFragmentRepository;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final DialogueFragmentRepository fragmentRepository;

    public AdminController(DialogueFragmentRepository fragmentRepository) {
        this.fragmentRepository = fragmentRepository;
    }

    public record FragmentRow(Long id, String source, Integer season, Integer episode,
                              String status, boolean goldStandard, int annotationsCount, String weightedScore) {
    }

    @GetMapping("/fragments")
    public List<FragmentRow> fragments(@RequestParam(defaultValue = "READY") FragmentStatus status,
                                       @RequestParam(defaultValue = "50") int limit) {
        return fragmentRepository.findByStatusOrderByCreatedAtDesc(status, Limit.of(limit)).stream()
                .map(this::toRow)
                .toList();
    }

    /**
     * Загрузка файла/ZIP.
     *
     * TODO (день 6): сохранить объект в бакет raw-uploads и опубликовать задачу
     * в RabbitMQ (routing key media.cut) — воркер заберёт её и нарежет.
     * Пока эндпоинт принимает файл и возвращает 501, чтобы фронт можно было собрать.
     */
    @PostMapping("/uploads")
    public ResponseEntity<String> upload(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED)
                .body("Загрузка ещё не подключена: " + file.getOriginalFilename());
    }

    private FragmentRow toRow(DialogueFragment f) {
        return new FragmentRow(f.getId(),
                f.getSource() != null ? f.getSource().getTitle() : null,
                f.getSeason(), f.getEpisode(), f.getStatus().name(), f.isGoldStandard(),
                f.getAnnotationsCount(), f.getWeightedScore().toPlainString());
    }
}

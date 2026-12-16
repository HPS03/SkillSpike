package SkillSpike.controller;

import SkillSpike.dto.RoomDtos.CreateRoomRequest;
import SkillSpike.dto.RoomDtos.RoomResponse;
import SkillSpike.dto.RoomDtos.SaveContentRequest;
import SkillSpike.dto.SubmissionDtos.CodeRequest;
import SkillSpike.dto.SubmissionDtos.RunResponse;
import SkillSpike.dto.SubmissionDtos.SubmissionDetail;
import SkillSpike.security.CurrentUser;
import SkillSpike.service.RoomService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class RoomController {

    private final RoomService roomService;

    @PostMapping("/api/rooms")
    @ResponseStatus(HttpStatus.CREATED)
    public RoomResponse create(@Valid @RequestBody CreateRoomRequest req) {
        return roomService.create(req, CurrentUser.require());
    }

    @GetMapping("/api/rooms/mine")
    public List<RoomResponse> mine() {
        return roomService.mine(CurrentUser.require());
    }

    @GetMapping("/api/rooms/{code}")
    public RoomResponse get(@PathVariable String code) {
        CurrentUser.require();
        return roomService.get(code);
    }

    @PostMapping("/api/rooms/{code}/run")
    public RunResponse run(@PathVariable String code, @Valid @RequestBody CodeRequest req) {
        return roomService.run(code, req, CurrentUser.require());
    }

    @PostMapping("/api/rooms/{code}/submit")
    public SubmissionDetail submit(@PathVariable String code, @Valid @RequestBody CodeRequest req) {
        return roomService.submit(code, req, CurrentUser.require());
    }

    /** Called by the collab server (not browsers) to save the live document. */
    @PutMapping("/api/internal/rooms/{code}/content")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void saveContent(@PathVariable String code, @RequestHeader(value = "X-Internal-Key", required = false) String key,
                            @Valid @RequestBody SaveContentRequest req) {
        roomService.saveContent(code, req.content(), req.language(), key);
    }
}

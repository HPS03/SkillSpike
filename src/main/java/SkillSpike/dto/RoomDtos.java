package SkillSpike.dto;

import SkillSpike.entity.Room;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class RoomDtos {
    private RoomDtos() {}

    public record CreateRoomRequest(
            /** Optional problem to practise; omit for a blank room. */
            String problemSlug,
            @Size(max = 120) String title,
            /** Optional starting language (default java). */
            String language) {}

    public record RoomResponse(String code, String title, Long problemId, String problemSlug, String problemTitle,
                               String ownerUsername, String content, String language, Instant createdAt,
                               Instant updatedAt) {
        public static RoomResponse from(Room r) {
            var p = r.getProblem();
            return new RoomResponse(r.getCode(), r.getTitle(), p == null ? null : p.getId(),
                    p == null ? null : p.getSlug(), p == null ? null : p.getTitle(),
                    r.getOwner().getUsername(), r.getContent(), r.getLanguage(), r.getCreatedAt(), r.getUpdatedAt());
        }
    }

    /** Used by the collab server to save the live document. */
    public record SaveContentRequest(@NotNull @Size(max = 65536) String content, String language) {}
}

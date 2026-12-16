package SkillSpike.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** A shared coding room. The live document is synced by the collab server; the latest code is saved here. */
@Entity
@Table(name = "rooms", indexes = @Index(name = "idx_room_owner", columnList = "owner_id"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Room {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Short random id used in the share link. */
    @Column(nullable = false, unique = true, length = 16)
    private String code;

    @Column(nullable = false, length = 120)
    private String title;

    /** Optional: the problem the room is practising. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "problem_id")
    private Problem problem;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(nullable = false, length = 200_000)
    private String content;

    /** Language id of the shared file (java, cpp, c, python, javascript). */
    @Column(nullable = false, length = 20)
    @Builder.Default
    private String language = "java";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (createdAt == null) createdAt = now;
        updatedAt = now;
    }
}

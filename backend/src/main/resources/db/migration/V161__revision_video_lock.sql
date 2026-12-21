create table episode_revision_video_lock (
    episode_id uuid not null references episode(id),
    shot_key text not null,
    shot_revision integer not null check (shot_revision > 0),
    script_revision integer not null check (script_revision > 0),
    render_id uuid not null unique references remotion_render(id),
    artifact_sha256 text not null check (artifact_sha256 ~ '^[a-f0-9]{64}$'),
    voice_take_id uuid not null references episode_revision_voice_take(id),
    inputs jsonb not null,
    director_note text not null,
    actor_issuer text not null,
    actor_subject text not null,
    locked_at timestamptz not null default now(),
    primary key (episode_id, shot_key)
);

-- A committed draft is not execution approval. No generated SHOT can be claimed
-- until a real isolated build/render capability and exact-SHA release are integrated.
-- Preserve the existing reviewable revision view and all approved/locked history.
create or replace function ep0072_shot04_revision_admitted(props jsonb) returns boolean language sql stable as $$
    select case when props ? 'sourceRevisionId' then false
        else not exists(select 1 from episode_director_shot_lock l
            where l.package_id::text=props->>'packageId' and l.shot_key='SHOT04') end
$$;

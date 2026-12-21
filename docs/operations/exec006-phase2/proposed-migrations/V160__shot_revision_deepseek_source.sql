-- Retain historical provenance and allow the explicitly configured DeepSeek revision provider.
alter table episode_shot_revision_message drop constraint episode_shot_revision_message_source_check;
alter table episode_shot_revision_message add constraint episode_shot_revision_message_source_check
    check (source in ('MANUAL','OPENAI','DEEPSEEK','DIRECTOR_LOCK'));

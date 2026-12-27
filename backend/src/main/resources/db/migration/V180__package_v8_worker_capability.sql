-- A package renderer is not implied by the generic native graph capability.
-- Default false keeps previous Workers and all incomplete candidates fail-closed.
alter table episode_factory_worker_capability add column package_v8_build_checked boolean not null default false;
alter table episode_factory_worker_capability add constraint package_v8_requires_universal_build
    check(not package_v8_build_checked or (build_checked and universal_scene_build_checked and reviewed_release_protocol and reviewed_baseline));

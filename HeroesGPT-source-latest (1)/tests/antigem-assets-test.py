#!/usr/bin/env python3
"""Check AntiGem source manifests, archived files, and external license links."""
import json
import pathlib
import tarfile

root = pathlib.Path(__file__).resolve().parents[1]
assets = root / "app/src/main/assets/repos"
index = json.loads((assets / "index.json").read_text(encoding="utf-8"))

expected_projects = {
    "antigem_antigem",
    "antigem_termux-api",
    "antigem_termux-x11",
    "antigem_antigem_for_pc",
    "antigem_browser_bridge",
    "antigem_languages",
    "antigem_pets_assets",
    "antigem_ecosystem",
}
projects = {p["name"]: p for p in index["projects"]}
assert expected_projects <= projects.keys(), expected_projects - projects.keys()
bundle_name = "antigem-ecosystem-bundle.tar.xz"
for name in expected_projects:
    assert projects[name]["bundle"] == bundle_name, (name, projects[name]["bundle"])
    assert projects[name]["count"] == len(projects[name]["files"]), name

expected_files = {}
for name in expected_projects:
    for entry in projects[name]["files"]:
        path = entry["path"]
        assert path not in expected_files, f"duplicate manifest path: {path}"
        expected_files[path] = entry["size"]

external = {p["source"]: p for p in index.get("externalRepositories", [])}
for source in (
    "antigem/antigem_plugins",
    "antigem/antigem_mini_apps",
    "antigem/antigem.github.io",
    "antigem/.github",
):
    assert source in external and external[source]["url"].startswith("https://github.com/"), source
assert external["antigem/antigem_pets"]["license"] == "Per asset"

bundle = assets / bundle_name
assert bundle.is_file() and bundle.stat().st_size > 0
with tarfile.open(bundle, "r:xz") as archive:
    actual_files = {m.name: m.size for m in archive if m.isfile()}
    missing = set(expected_files) - set(actual_files)
    assert not missing, f"manifest paths missing in bundle: {sorted(missing)[:5]}"
    wrong_sizes = [
        (path, size, actual_files[path])
        for path, size in expected_files.items()
        if actual_files[path] != size
    ]
    assert not wrong_sizes, f"source size mismatch: {wrong_sizes[:5]}"
    assert "antigem_termux-api/LICENSE" in actual_files
    assert "antigem_ecosystem/ANTIGEM_ECOSYSTEM_LICENSES.md" in actual_files
    for pet in ("capy", "hoot", "inky", "nibble", "pip", "sprout"):
        assert f"antigem_pets_assets/pets/{pet}/store.json" in actual_files
        for state in ("idle", "thinking", "working", "drag", "error", "sleeping"):
            assert f"antigem_pets_assets/pets/{pet}/pack/{state}.png" in actual_files

print(
    f"AntiGem source library verified: {len(expected_projects)} projects, "
    f"{len(expected_files)} files, {len(external)} linked repositories."
)

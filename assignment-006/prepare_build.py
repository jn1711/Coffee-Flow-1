"""Prepare an isolated Maven build with a release version and ArchUnit tests."""

import argparse
from pathlib import Path
import shutil
from xml.etree import ElementTree as ET

from semver import VERSION


MAVEN_NS = "http://maven.apache.org/POM/4.0.0"


def prepare_build(version, destination):
    materials = Path(__file__).resolve().parent
    project = materials.parent
    destination.mkdir(parents=True)
    for directory in ("src", ".mvn"):
        shutil.copytree(project / directory, destination / directory)
    shutil.copy2(project / "mvnw", destination)
    (destination / "docs").mkdir()
    for contract in ("openapi-v1.json", "openapi-v2.json"):
        shutil.copy2(project / "docs" / contract, destination / "docs")

    ET.register_namespace("", MAVEN_NS)
    ET.register_namespace("xsi", "http://www.w3.org/2001/XMLSchema-instance")
    pom = ET.parse(project / "pom.xml")
    pom.find(f"{{{MAVEN_NS}}}version").text = version
    dependencies = pom.find(f"{{{MAVEN_NS}}}dependencies")
    dependency = ET.SubElement(dependencies, f"{{{MAVEN_NS}}}dependency")
    for key, value in {
        "groupId": "com.tngtech.archunit",
        "artifactId": "archunit",
        "version": "1.4.1",
        "scope": "test",
    }.items():
        ET.SubElement(dependency, f"{{{MAVEN_NS}}}{key}").text = value
    ET.indent(pom)
    pom.write(destination / "pom.xml", encoding="utf-8", xml_declaration=True)

    architecture = destination / "src/test/java/com/example/coffee/architecture"
    architecture.mkdir(parents=True, exist_ok=True)
    shutil.copy2(materials / "CoffeeArchitectureTest.java", architecture)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("version")
    parser.add_argument("destination", type=Path)
    args = parser.parse_args()
    if not VERSION.fullmatch("v" + args.version):
        parser.error("version must be MAJOR.MINOR.PATCH")
    prepare_build(args.version, args.destination)

#!/usr/bin/env bash
# Package the `languagetool-android` module and run the ExampleChecker main.
# Usage: ./scripts/package_and_run_android.sh

set -euo pipefail

REPO_ROOT="$(cd "$(dirname "$0")/.." && pwd)"
MODULE="languagetool-android"
MAIN_CLASS="org.languagetool.android.ExampleChecker"

echo "Working from repo root: ${REPO_ROOT}"
cd "${REPO_ROOT}"

echo "1) Install required modules to local repo (core + en + android)"
mvn -q -pl languagetool-core,languagetool-language-modules/en,${MODULE} -am -DskipTests install

echo "2) Package the android module"
mvn -q -pl ${MODULE} -am -DskipTests package

echo "3) Copy runtime dependencies for ${MODULE} into target/lib"
mvn -q -pl ${MODULE} dependency:copy-dependencies -DincludeScope=runtime -DoutputDirectory=${REPO_ROOT}/${MODULE}/target/lib

echo "4) Run ExampleChecker via java -cp using the copied runtime deps"
ANDROID_JAR=$(ls ${REPO_ROOT}/${MODULE}/target/${MODULE}-*.jar | head -n1)
if [ -z "${ANDROID_JAR}" ]; then
	ANDROID_JAR=${REPO_ROOT}/${MODULE}/target/${MODULE}.jar
fi
CLASSPATH="${ANDROID_JAR}:${REPO_ROOT}/${MODULE}/target/lib/*"
echo "Running: java -cp ${CLASSPATH} ${MAIN_CLASS}"
java -cp "${CLASSPATH}" ${MAIN_CLASS}

echo "Done."

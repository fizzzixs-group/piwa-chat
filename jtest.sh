set -eu
mkdir -p /tmp/test05
java -cp /tmp/ec/usr/share/java/eclipse-jdt-core.jar org.eclipse.jdt.internal.compiler.batch.Main -proc:none -17 -d /tmp/test05 Recall.java SceneTest.java "$@"

set -eu
D=/tmp/pclasses06
mkdir -p "$D"
A=/tmp/android-34/android.jar
java -cp /tmp/ec/usr/share/java/eclipse-jdt-core.jar org.eclipse.jdt.internal.compiler.batch.Main -proc:none -8 -bootclasspath "$A:/tmp/android-14/core-lambda-stubs.jar" -d "$D" Main.java Model.java Recall.java History.java
/tmp/android-14/d8 --lib "$A" --min-api 26 --output "$D" "$D"/chat/piwa/*.class

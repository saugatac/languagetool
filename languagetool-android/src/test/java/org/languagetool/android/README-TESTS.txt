This module now provides a runnable `ExampleChecker` main under `src/main/java`.

To run it locally from the project root use:

mvn -pl languagetool-android -am exec:java -Dexec.mainClass=org.languagetool.android.ExampleChecker

Note: The example disables remote rules and AI rules so it runs offline.

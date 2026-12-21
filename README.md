# RankBegger 1.3.5

Minecraft 1.8.9, Forge 11.15.1.2318, stable_22 mappings, JDK 8 and the included Gradle 4.4.1 wrapper.

Set JAVA_HOME to your JDK 8 folder. From this directory in PowerShell, run

    .\gradlew.bat --offline --no-daemon clean build reobfJar

Offline builds require a populated Gradle and Forge cache. Omit --offline for first-time dependency downloads. Use build/libs/RankBegger-1.3.5.jar in your Forge mods directory. Keep only one version enabled.

## Local AI

Select a model under Local AI > Install. Use !ai "hello" to test privately. For public mentions, choose Replies only or Both in Configure. Repeated mentions defaults to Use cooldown. Reply to each queues one reply per matching public line, including identical lines. It keeps review, typing delay and at least four seconds between AI sends. A full queue skips new lines after 64 waiting. Session, rank, gift and settings resets discard pending replies.

## Source

Java code is under src/main/java/com/example/begger. See handler/BeggerHandler for chat and tick events, local/LocalModel for AI scheduling and settings, local/Review for output checks, and local/MenuScreen for the configuration screen. Resources are under src/main/resources. Keep the hidden .res directory when copying assets.
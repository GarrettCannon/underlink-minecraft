# Recipes take the Minecraft version as `mc`, one of the files in versions/:
#   just mc=26.3 build

mc := `sed -n 's/^mc=//p' gradle.properties`

# Run the game with the mod (debug).
dev loader="fabric":
    ./gradlew -Pmc={{mc}} :{{loader}}:runClient

# Run the unit tests and build both mod jars, collected in dist/.
build:
    ./gradlew -Pmc={{mc}} build

# Build the mod jars for every Minecraft version in versions/.
build-all:
    for f in versions/*.properties; do ./gradlew -Pmc="$(basename "$f" .properties)" build || exit 1; done

# The unit tests: the tunnel over loopback, with no relay and no discovery.
test:
    ./gradlew :core:test

# Start a real client, hidden, with the packaged jar and let it host and join by itself.
# Goes through the public relays, so it needs a network. Needs gamescope.
selftest loader="fabric":
    scripts/selftest.sh {{loader}} {{mc}}

# The self-test on every loader and every Minecraft version in versions/.
selftest-all:
    #!/usr/bin/env bash
    failed=0
    for f in versions/*.properties; do
      for loader in fabric neoforge; do
        scripts/selftest.sh "$loader" "$(basename "$f" .properties)" || failed=1
      done
    done
    exit $failed

# Remove build output.
clean:
    rm -rf core/build fabric/build neoforge/build dist

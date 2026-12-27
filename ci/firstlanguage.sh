# The language step of the first start, sourced by the CI scripts that go past it: after a fresh install Broady shows its
# languages before the first-run card. English is in the app, so picking it needs no network.

here() { python3 "$HERE/$1" "${@:2}"; }

# Needs label. A command that runs a script of this folder in another way than here can be named, as ci/boot.sh does.
first_language() { # first_language [command]
    local run=${1:-here}
    for _ in $(seq 1 20); do
        if "$run" tapbytext.py "$(label language_name)" --exact >/dev/null 2>&1; then
            sleep 1
            if "$run" tapbytext.py "$(label action_next)" --exact --desc >/dev/null 2>&1; then
                sleep 3
                return 0
            fi
        fi
        sleep 1
    done
    echo "the first start does not ask for the language" >&2
    return 1
}

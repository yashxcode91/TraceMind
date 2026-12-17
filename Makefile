.PHONY: test

PYTHON_BIN ?= python3

test:
	PYTHON_BIN="$(PYTHON_BIN)" ./scripts/test-all.sh

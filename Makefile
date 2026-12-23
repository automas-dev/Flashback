GRADLE ?= ./gradlew
GRADLE_FLAGS ?=

.DEFAULT_GOAL := help

.PHONY: help setup build jar test test-one coverage lint format check run-client clean sources

help: ## Show available targets
	@grep -E '^[a-zA-Z_-]+:.*?## ' $(MAKEFILE_LIST) | awk 'BEGIN {FS = ":.*?## "}; {printf "  \033[36m%-12s\033[0m %s\n", $$1, $$2}'

setup: ## Download dependencies and generate Minecraft sources for IDEs
	$(GRADLE) $(GRADLE_FLAGS) classes testClasses
	$(GRADLE) $(GRADLE_FLAGS) genSources

build: ## Compile, run tests and assemble the mod jar (build/libs)
	$(GRADLE) $(GRADLE_FLAGS) build

jar: ## Assemble the mod jar without running tests
	$(GRADLE) $(GRADLE_FLAGS) assemble

test: ## Run the test suite
	$(GRADLE) $(GRADLE_FLAGS) test

test-one: ## Run tests matching a filter, e.g. make test-one T='*ReplayTest*'
	@test -n "$(T)" || (echo "Usage: make test-one T='<test filter>'" && exit 1)
	$(GRADLE) $(GRADLE_FLAGS) test --tests '$(T)'

coverage: ## Run tests, write a coverage report (build/reports/jacoco) and check minimums
	$(GRADLE) $(GRADLE_FLAGS) jacocoTestReport jacocoTestCoverageVerification

lint: ## Check formatting (Spotless) and lint rules (Checkstyle)
	$(GRADLE) $(GRADLE_FLAGS) --continue spotlessCheck checkstyleMain checkstyleTest

format: ## Fix formatting problems
	$(GRADLE) $(GRADLE_FLAGS) spotlessApply

check: ## Run all verification tasks
	$(GRADLE) $(GRADLE_FLAGS) check

run-client: ## Launch the Minecraft client with the mod in dev
	$(GRADLE) $(GRADLE_FLAGS) runClient

sources: ## Generate decompiled Minecraft sources
	$(GRADLE) $(GRADLE_FLAGS) genSources

clean: ## Remove build outputs
	$(GRADLE) $(GRADLE_FLAGS) clean

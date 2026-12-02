JAVAC ?= javac
JAVA  ?= java
OUT   := out
MAIN_SRC := $(shell find src/main/java -name '*.java')
TEST_SRC := $(shell find src/test/java -name '*.java')

.PHONY: build test fuzz demo serve clean

build:
	@mkdir -p $(OUT)/main
	$(JAVAC) -Xlint:all -d $(OUT)/main $(MAIN_SRC)

test: build
	@mkdir -p $(OUT)/test
	$(JAVAC) -Xlint:all -cp $(OUT)/main -d $(OUT)/test $(TEST_SRC)
	$(JAVA) -cp $(OUT)/main:$(OUT)/test com.storefront.pricing.AllTests

fuzz: test
	$(JAVA) -cp $(OUT)/main:$(OUT)/test com.storefront.pricing.FuzzCheck 20000 42

demo: build
	$(JAVA) -cp $(OUT)/main com.storefront.pricing.app.Main quote --cart examples/cart.json

serve: build
	$(JAVA) -cp $(OUT)/main com.storefront.pricing.app.Main serve --port 8080

clean:
	rm -rf $(OUT)

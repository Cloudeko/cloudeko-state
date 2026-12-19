package dev.cloudeko.state.tests.contract;

import org.junit.jupiter.api.Nested;

public abstract class ContractSuite {

  protected abstract TestBackend testBackend();

  @Nested
  class Token extends TokenGrpcContractTest {

    @Override
    protected TestBackend testBackend() {
      return ContractSuite.this.testBackend();
    }
  }

  @Nested
  class Validation extends ValidationGrpcContractTest {

    @Override
    protected TestBackend testBackend() {
      return ContractSuite.this.testBackend();
    }
  }

  @Nested
  class WriteValidation extends WriteValidationGrpcContractTest {

    @Override
    protected TestBackend testBackend() {
      return ContractSuite.this.testBackend();
    }
  }

  @Nested
  class Expiry extends ExpiryGrpcContractTest {

    @Override
    protected TestBackend testBackend() {
      return ContractSuite.this.testBackend();
    }
  }

  @Nested
  class Range extends RangeGrpcContractTest {

    @Override
    protected TestBackend testBackend() {
      return ContractSuite.this.testBackend();
    }
  }

  @Nested
  class Page extends PageGrpcContractTest {

    @Override
    protected TestBackend testBackend() {
      return ContractSuite.this.testBackend();
    }
  }

  @Nested
  class Password extends PasswordGrpcContractTest {

    @Override
    protected TestBackend testBackend() {
      return ContractSuite.this.testBackend();
    }
  }

  @Nested
  class Entry extends EntryClientContractTest {

    @Override
    protected TestBackend testBackend() {
      return ContractSuite.this.testBackend();
    }
  }

  @Nested
  class Condition extends ConditionClientContractTest {

    @Override
    protected TestBackend testBackend() {
      return ContractSuite.this.testBackend();
    }
  }

  @Nested
  class List extends ListClientContractTest {

    @Override
    protected TestBackend testBackend() {
      return ContractSuite.this.testBackend();
    }
  }

  @Nested
  class Http extends HttpContractTest {

    @Override
    protected TestBackend testBackend() {
      return ContractSuite.this.testBackend();
    }
  }
}

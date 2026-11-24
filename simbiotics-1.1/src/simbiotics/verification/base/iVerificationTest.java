package simbiotics.verification.base;

/**
 * Created by jonny on 23/11/17.
 */
public interface iVerificationTest {

    void initialise();
    void run();
    void finish();

    String getTestId();
    void setTestId(String test_id);
}

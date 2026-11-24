package simbiotics.verification.base;

import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.plugs.base.Exporter;

import java.io.IOException;

/**
 * Created by jonny on 23/11/17.
 */
public abstract class VerificationTest implements iVerificationTest {

    public String test_id;
    public Exporter exporter;

    public VerificationTest(){
        this("unnamed_test");
    }
    public VerificationTest(String test_id){
        setTestId(test_id);
        prepareTest();
    }
    public void prepareTest(){
        SimbioticsConfig.results_dir = "/home/jonny/project/biofilm/results/verification/";
        exporter = new Exporter(test_id+"/");
        exporter.setExporterId("data");
        exporter.init(null, true);
    }
    public void finish(){
        try{
            exporter.export(true);
        }catch(IOException e){
            e.printStackTrace();
        }
    }

    public void setTestId(String test_id){
        this.test_id = test_id;
    }

    public String getTestId(){
        return test_id;
    }

}

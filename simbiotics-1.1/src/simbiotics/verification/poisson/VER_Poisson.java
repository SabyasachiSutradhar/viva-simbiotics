package simbiotics.verification.poisson;

import simbiotics.verification.base.VerificationTest;

import java.util.ArrayList;

/**
 * Created by jonny on 23/11/17.
 */
public class VER_Poisson extends VerificationTest {

    public static void main(String[] args){
        VER_Poisson poisson = new VER_Poisson();
        poisson.initialise();
        poisson.run();
        poisson.finish();
    }

    public ArrayList<Double> lambdas = new ArrayList<>();
    public int samples;

    public VER_Poisson(){
        super("poisson");
    }

    public void initialise(){
        lambdas.add(0.1);
        lambdas.add(1.0);
        lambdas.add(10.0);

        samples = 10000;

        for(double lambda : lambdas)
            exporter.print("lambda"+String.valueOf(lambda));
        exporter.println();
    }

    public void run(){
        for(int i = 0; i < samples; i++){
            for(double lambda : lambdas)
                exporter.print(String.valueOf(getPoisson(lambda)));
            exporter.println();
        }
    }

    public int getPoisson(double lambda){
        double L = Math.exp(-lambda);
        double p = 1.0;
        int k = 0;

        do{
            k++;
            p *= Math.random();
        }while(p > L);

        return k - 1;
    }
}

package simbiotics.library.behaviour.grn.examples;

/**
 * Created by jonny on 31/10/15.
 */

import simbiotics.plugs.base.Species;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.plugs.interfaces.iState;
import simbiotics.library.behaviour.grn.systems.DifferentialGRNSimple;

import java.awt.*;
import java.util.ArrayList;
import java.util.Random;


/**
 * Created by jonny on 31/10/15.
 */
/*
* Representation of the repressilator ODE system with quorum coupling
*/
public class QuorumRepressilator extends DifferentialGRNSimple {

    /** Variables **/
    private boolean uniform_initial_conditions = false;
    protected double beta;
    protected double k;
    protected double external_concentration;
    protected double permeation_constant;
    protected String substance_id;

    /** Constructors **/
    public QuorumRepressilator(){
        super();
    }
    public QuorumRepressilator(String chemical_id){
        super();
        this.substance_id = chemical_id;
        permeation_constant = 2.0;
        generateBeta();
    }

    /** Run the QuorumOscillator **/
    public void run(){

        // sense and store chemical level at position of the bacterium
        external_concentration = agent.getBody().getExtracellularConcentration(substance_id);

        // integrate
        super.run();

        // Adjust the external chemical field
        double dS = external_concentration - k;
        agent.getBody().getExtracellularChemicals().get(substance_id).addQuantity(permeation_constant * (-dS));

        // Modify the cell colour based on internal concentration
        int R = 255 - (int)(255 * (double)agent.getStates().getState("lacI").getValue() * 0.111);
        int G = 255 - (int)(255 * (double)agent.getStates().getState("tetR").getValue() * 0.111);
        int B = 128 - (int)(128 * (double)agent.getStates().getState("cI").getValue() * 0.111);
        if(G < 0) G = 0;
        if(B < 0) B = 0;
        if(R < 0) R = 0;
        agent.getBody().setColor(new Color(R, G, B, 150));
    }

    /** Derivative system - the equations **/
    public double[] derivativeSystem(double x, double[] y){
        double[] dy = new double[species_ids.length];

        double alpha = 216,
                nExp = 2.0,
                ks0 = 1,
                ks1 = 0.01,
                kappa = 20;

        dy[0] = -y[0] + alpha/(1 + Math.pow(y[5], nExp));
        dy[1] = -y[1] + alpha/(1 + Math.pow(y[3], nExp));
        dy[2] = -y[2] + alpha/(1 + Math.pow(y[4], nExp)) + (kappa*y[6])/(1 + y[6]);

        dy[3] = beta*(y[0]-y[3]);
        dy[4] = beta*(y[1]-y[4]);
        dy[5] = beta*(y[2]-y[5]);

        dy[6] = -ks0*y[6] + ks1*y[3] - permeation_constant*(y[6] - external_concentration);
        return dy;
    }

    /** Initial conditions for the ODE system **/
    public ArrayList<iState> getInitialStates() {
        ArrayList<iState> genes = new ArrayList<>();


        if(uniform_initial_conditions){
            genes.add(new Species("tetR_mrna", "mrna", 1.728));
            genes.add(new Species("tetR", "protein", 9.363));
            genes.add(new Species("cI_mrna", "mrna", 0.4414));
            genes.add(new Species("cI", "protein", 0.4414));
            genes.add(new Species("lacI_mrna", "mrna", 184));
            genes.add(new Species("lacI", "protein", 155.1));
            genes.add(new Species("flux", "val", 1.5));
            k = 1.5;
        }else{
            Random r = new Random();
            genes.add(new Species("tetR_mrna", "mrna", r.nextDouble()));
            genes.add(new Species("tetR", "protein", 100 * r.nextDouble()));
            genes.add(new Species("cI_mrna", "mrna", r.nextDouble()));
            genes.add(new Species("cI", "protein", 100 * r.nextDouble()));
            genes.add(new Species("lacI_mrna", "mrna", r.nextDouble()));
            genes.add(new Species("lacI", "protein", 100 * r.nextDouble()));
            genes.add(new Species("flux", "val", 0.5 * r.nextDouble()));
            k = 0.5 * r.nextDouble();
        }
        return genes;
    }

    /** Parameter Beta - ratio between mRNA and protein lifetimes **/
    public void generateBeta(){
        Random r = new Random();
        beta = 1.0 + 0.05 * r.nextGaussian();
    }

    /** Get a copy of this repressilator **/
    public iBehaviour getCopy() {
        return new QuorumRepressilator(substance_id);
    }
}
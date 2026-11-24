package simbiotics.library.behaviour.grn.examples;

/**
 * Created by jonny on 31/10/15.
 */

import simbiotics.plugs.base.Species;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.plugs.interfaces.iState;
import simbiotics.library.behaviour.grn.systems.DifferentialGRNSimple;
import simbiotics.utils.tools.Cloner;

import java.awt.*;
import java.util.ArrayList;


/**
 * Created by jonny on 31/10/15.
 */
/*
* Representation of the repressilator ODE system with quorum coupling
*/
public class StripeGRN extends DifferentialGRNSimple {

    /** Variables **/

    public double kc = 500;
    public double p1 = 1.0;
    public double p2 = 10.0;

    public double p3 = 5.0;
    public double p4 = 10.0;
    public double p5 = 50.0;

    public double d0 = 1.0;

    public double d1 = 0.1;
    public double d2 = 0.1;

    public double d3 = 0.1;
    public double d4 = 0.1;
    public double d5 = 0.1;
    /** Constructors **/
    public StripeGRN(){
        super();
    }

    /** Run the QuorumOscillator **/
    public void run(){
        // integrate
        super.run();


        // Modify the cell colour based on internal concentration
        int R = (int) ((double)agent.getStates().getState("R").getValue() * 25.0);
        int G = (int) ((double)agent.getStates().getState("G").getValue() * 25.0);
        int B = (int) ((double)agent.getStates().getState("B").getValue() * 25.0);
        R = R > 255 ? 255 : R < 0 ? 0 : R;
        G = G > 255 ? 255 : G < 0 ? 0 : G;
        B = B > 255 ? 255 : B < 0 ? 0 : B;
        agent.getBody().setColor(new Color(R, G, B, 150));
    }

    /** Derivative system - the equations **/
    public double[] derivativeSystem(double x, double[] y){
        double[] dy = new double[species_ids.length];


        dy[0] = - d0 * y[0];

        dy[1] = (p1 * y[0] * kc) - d1 * y[1];
        dy[2] = (p2 * y[0] * kc) - d2 * y[2];

        dy[3] = (p3 * y[0] * kc) - d3 * y[3];
        dy[4] = (p4 * y[1] * kc) - d4 * y[4];
        dy[5] = (p5 * y[2] * kc) - d5 * y[5];

        return dy;
    }

    /** Initial conditions for the ODE system **/
    public ArrayList<iState> getInitialStates() {
        ArrayList<iState> genes = new ArrayList<>();


        genes.add(new Species("30C6HSL", "chemical", 0));
        genes.add(new Species("LacI", "chemical", 0));
        genes.add(new Species("cI", "chemical", 0));
        genes.add(new Species("R", "chemical", 0));
        genes.add(new Species("G", "chemical", 0));
        genes.add(new Species("B", "chemical", 0));

        return genes;
    }

    /** Get a copy of this repressilator **/
    public iBehaviour getCopy() {

        StripeGRN stripe_grn = new StripeGRN();
        stripe_grn.kc = kc;
        stripe_grn.p1 = p1;
        stripe_grn.p2 = p2;
        stripe_grn.p3 = p3;
        stripe_grn.p4 = p4;
        stripe_grn.p5 = p5;
        stripe_grn.d0 = d0;
        stripe_grn.d1 = d1;
        stripe_grn.d2 = d2;
        stripe_grn.d3 = d3;
        stripe_grn.d4 = d4;
        stripe_grn.d5 = d5;

        return Cloner.cloneBehaviour(stripe_grn, this);
    }
}
package simbiotics.library.behaviour.grn;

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
public class BoundaryDetectionGRNSender extends DifferentialGRNSimple {

    /** Variables **/

    /** Constructors **/
    public BoundaryDetectionGRNSender(){
        super();
    }

    /** Run the QuorumOscillator **/
    public void run(){
        // integrate
        super.run();

        // Modify the cell colour based on internal concentration
        int B = (int) ((double)agent.getStates().getState("CFP").getValue() * 100);
        if(B < 0) B = 0;
        if(B > 255) B = 255;
        agent.getBody().setColor(new Color(0, 140, B, 255));
    }

    /** Derivative system - the equations **/
    public double[] derivativeSystem(double x, double[] y){
        double[] dy = new double[species_ids.length];

        double k1 = 50;
        double k2 = 0.05;
        double k3 = 1;
        double k4 = 100;
        double d1 = 0.1;
        double d2 = 0.1;
        double g1 = 0.001;
        double g2 = 0.001;

        dy[0] = ((k1 * y[1]) / (k2 + y[1]));
        dy[1] = d1 - (g1 * y[1]);
        dy[2] = d2 + ((k3 * Math.pow(y[0], 2)) / (k4 + Math.pow(y[0], 2))) - (g2 * y[2]);

        return dy;
    }

    /** Initial conditions for the ODE system **/
    public ArrayList<iState> getInitialStates() {
        ArrayList<iState> genes = new ArrayList<>();


        genes.add(new Species("AHL", "chemical", 0));
        genes.add(new Species("LuxI", "chemical", 0));
        genes.add(new Species("CFP", "chemical", 0));

        return genes;
    }

    /** Get a copy of this repressilator **/
    public iBehaviour getCopy() {
        return Cloner.cloneBehaviour(new BoundaryDetectionGRNSender(), this);
    }
}
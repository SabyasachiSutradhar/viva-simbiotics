package simbiotics.library.behaviour.grn;

/**
 * Created by jonny on 31/10/15.
 */

import simbiotics.plugs.base.Species;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.plugs.interfaces.iState;
import simbiotics.library.behaviour.grn.systems.DifferentialGRNSimple;

import java.awt.*;
import java.util.ArrayList;


/**
 * Created by jonny on 31/10/15.
 */
/*
* Representation of the repressilator ODE system with quorum coupling
*/
public class BoundaryDetectionGRNReceiver extends DifferentialGRNSimple {

    int max = 0;
    int min = 0;
    /** Variables **/

    /** Constructors **/
    public BoundaryDetectionGRNReceiver(){
        super();
    }

    /** Run the QuorumOscillator **/
    public void run(){
        // integrate
        super.run();


        // Modify the cell colour based on internal concentration
        int VFP = (int) ((double)agent.getStates().getState("YFP").getValue());

        /*//max = Math.max(max, 0);
       // min = Math.min(min, 50);
        min = 10;
        max = 50;
        int new_min = 0;
        int new_max = 255;

        int new_value = ( (G - min) / (max - min) ) * (new_max - new_min) + new_min;

        G = new_value > 255 ? 255 : new_value < 0 ? 0 : new_value;*/

        int base_value = 0;

        VFP = mapRange(VFP, 0, 1000, 0, 255);
        VFP -= base_value;
        VFP = VFP > 255 ? 255 : VFP < 0 ? 0 : VFP;

        int red = base_value + VFP;
        int green = base_value + VFP;
        int blue  = 0;
        agent.getBody().setColor(new Color(red, green, blue, 255));
    }

    public int mapRange(double value, double min1, double max1, double min2, double max2) {
        return (int)(min2 + ((value - min1) / (max1 - min1)) * (max2 - min2));
    }
    /** Derivative system - the equations **/
    public double[] derivativeSystem(double x, double[] y){
        double[] dy = new double[species_ids.length];

        double k5 = 0.1;
        double k6 = 1;
        double k3 = 5.0;
        double k4 = 125;
        double d3 = 0.01;
        double d2 = 0.1;
        double g3 = 0.001;
        double g2 = 0.01;
        double D1 = 1;
        double S = 10;

        double AHLe = agent.getBody().getExtracellularConcentration("AHL");
        double AHLi = agent.getBody().getIntracellularConcentration("AHL");

        dy[0] = -((k5 * y[1] * y[0]) / (k6 + y[0]));// + D1 * (AHLe - AHLi) * (S / agent.getBody().getVolume());
        dy[1] = d3 - (g3 * y[1]);
        dy[2] = d2 + ((k3 * Math.pow(y[0], 2)) / (k4 + Math.pow(y[0], 2))) - (g2 * y[2]);

        double dAHLe = -D1 * (AHLe - AHLi) * (S / agent.getBody().getVolume() * 2) + (Math.pow(D1, 2) * AHLe);

        //agent.getBody().modifyExtracellularQuantity("AHL", dAHLe);
        return dy;
    }

    /** Initial conditions for the ODE system **/
    public ArrayList<iState> getInitialStates() {
        ArrayList<iState> genes = new ArrayList<>();


        genes.add(new Species("AHL", "chemical", 0));
        genes.add(new Species("AiiA", "chemical", 0));
        genes.add(new Species("YFP", "chemical", 0));

        return genes;
    }

    /** Get a copy of this repressilator **/
    public iBehaviour getCopy() {
        return new BoundaryDetectionGRNReceiver();
    }
}
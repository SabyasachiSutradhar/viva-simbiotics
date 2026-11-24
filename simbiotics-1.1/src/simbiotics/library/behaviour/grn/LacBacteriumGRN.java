package simbiotics.library.behaviour.grn;

/**
 * Created by jonny on 31/10/15.
 */

import simbiotics.plugs.base.Species;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.plugs.interfaces.iState;
import simbiotics.library.behaviour.grn.genes.ProteinData;
import simbiotics.library.behaviour.grn.systems.DifferentialGRNSimple;

import java.awt.*;
import java.util.ArrayList;


/**
 * Created by jonny on 31/10/15.
 */
public class LacBacteriumGRN extends DifferentialGRNSimple {

    /** Variables **/
    public String substance_id;

    /** Constructors **/
    public LacBacteriumGRN(){
        super();
    }
    public LacBacteriumGRN(String substance_id){
        super();
        this.substance_id = substance_id;
    }
    /** Get a copy of this repressilator **/
    public iBehaviour getCopy() {
        return new LacBacteriumGRN(substance_id);
    }

    public void apply(){
        super.apply();
      //  System.out.println(((ProteinData) cell.getState("luxI").getData()).protein);
      //  System.out.println(((ProteinData) cell.getState("sfGFP").getData()).protein);
    }

    /** Run the QuorumOscillator **/
    public void run(){
        // integrate
        super.run();

        double gfp = ((ProteinData) agent.getState("luxI").getValue()).protein;

        System.out.println(gfp * 20000);
        int a = (int)(gfp * 20000);
        a = a > 255 ? 255 : a;

        //System.out.println(a);
        agent.getBody().setColor(new Color(255, 100, 150, a));
    }

    /** Derivative system - the equations **/
    public double[] derivativeSystem(double x, double[] y){
        double[] dy = new double[species_ids.length];

        // Parameters for the ODE system
        double k1 = 9;				// [min-1]
        double OT = 1e-3;          	// [uM]
        double RTK2 = 1e5;
        double K1 = 0.012;        	// [uM-2]
        double delta = 0.82;       	// [min-1]
        double beta = 500;         	// [uM]
        double k2 = 0.0055;        	// [min-1]
        double alpha = 60000;      	// [min-1]

        // lac permease generation rate
        double Rgen = k1*OT*(( 1 + K1*(Math.pow(y[1],2)) )/(1 + K1*Math.pow(y[1],2) + RTK2 ));

        // d[Y]/dt - internal permease conc. [uM]
        dy[0] = Rgen - k2*y[0];

        double external_concentration = agent.getBody().getExtracellularConcentration(substance_id);
        // d[getInstance]/dt - internal inducer conc. [uM]
        dy[1] = (alpha * external_concentration * y[0])/(beta + external_concentration) + delta*(external_concentration - y[1]) - k2*y[1];

        return dy;
    }

    /** Initial conditions for the ODE system **/
    public ArrayList<iState> getInitialStates() {
        ArrayList<iState> genes = new ArrayList<>();

        // create the relevant genes and their initial protein concentrations
        genes.add(new Species("luxI", "protein", 0.025));
        genes.add(new Species("sfGFP", "protein", 0.0));


        return genes;
    }

}
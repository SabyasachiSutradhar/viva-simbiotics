package simbiotics.library.behaviour.grn;

/**
 * Created by jonny on 31/10/15.
 */

import simbiotics.plugs.base.Species;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iState;
import simbiotics.library.behaviour.grn.systems.DifferentialGRNSimple;

import java.util.ArrayList;


/**
 * Created by jonny on 31/10/15.
 */
public class CharlesGRNbackup extends DifferentialGRNSimple {

    /** Variables **/
    protected double dIn;

    /** Constructors **/
    public CharlesGRNbackup(){
        super();
    }
    public iBehaviour getCopy() {
        return new CharlesGRNbackup();
    }

    public void apply(){

    }

    /** Run the QuorumOscillator **/
    public void run(iAgent cell){
        // integrate
        super.run();

        //cell.getBody().setColor(new Color(100, 20, 150, 150));
    }

    /** Derivative system - the equations **/
    public double[] derivativeSystem(double x, double[] y){
        double[] dy = new double[species_ids.length];

        // Various parameter_map from the paper:
        double tf = 216,        // bound transcription factor
                ftf = 2.0,      // free transcription factor
                k1 = 2.0,       // promoter open state
                k2 = 1,         // promoter active state
                k3 = 0.01,      // promoter inactive state
                rbs = 20,       // ribosome binding site strength
                deltaS = 0.4;   // signal molecule degradation over time

        // rate of change of a, b, c: mRNA transcribed from tetR, cI, lacI respectively
        dy[0] = rbs * ((k1 + k2*tf)/(1+ k1 + k2*tf + k3*ftf)) - deltaS;
        dy[1] = rbs * ((k1 + k2*tf)/(1+ k1 + k2*tf + k3*ftf)) - deltaS;

        return dy;
    }

    /** Initial conditions for the ODE system **/
    public ArrayList<iState> getInitialStates() {
        ArrayList<iState> genes = new ArrayList<>();

        // create the relevant genes and their initial protein concentrations
        genes.add(new Species("luxI", "gene", 1.0));
        genes.add(new Species("sfGFP", "gene", 1.0));

        // set the initial concentration of the inducer (arabinose)
        dIn = 1.5;

        return genes;
    }
}
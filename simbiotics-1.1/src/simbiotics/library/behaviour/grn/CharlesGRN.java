package simbiotics.library.behaviour.grn;

/**
 * Created by jonny on 31/10/15.
 */

import simbiotics.plugs.base.Species;
import simbiotics.plugs.interfaces.iState;
import simbiotics.library.behaviour.grn.systems.DifferentialGRNSimple;

import java.util.ArrayList;


/**
 * Created by jonny on 31/10/15.
 */
public class CharlesGRN extends DifferentialGRNSimple {

    /** Constructors **/
    public CharlesGRN(){
        super();
    }
    public CharlesGRN getCopy(){
        return new CharlesGRN();
    }

    /** Run the QuorumOscillator **/
    public void run(){
        // integrate
        super.run();

        // calculate the green-ness bros
      //  int green = (int)((ProteinData)cell.getState("sfGFP").getData()).protein * 2;

        // bound green between 0 and 255
       // green = green > 255 ? 255 : green < 0 ? 0 : green;

        // set that cell colour maaayn!
        //cell.setColor(new Color(100, green, 100, 150));
    }

    /** Derivative system - the equations **/
    public double[] derivativeSystem(double x, double[] y){
        double[] dy = new double[species_ids.length];


        double k1 = 0.009,              // promoter open state
               k2C = 37.5,              // promoter active state (AraC and arabinose)
               k3C = 3.4,               // promoter inactive state (AraC only)
               rbs = 1,                 // ribosome binding site strength
               deltaS = 0.00000194;     // protein molecule degradation over time, half-life is 40-45 minutes (so 42 mins) [per hour]

        // since the protein has a half-life of 42 minutes, but the simulation timestep is in centi-seconds (0.01s)
        // then we must scale the constant - so 42/60 gets our rate per hour (0.7), we then find it in minutes by dividng by 60
        // to get 0.0116, then we find it in seconds by dividing by 60 to get 0.000194, and to find it in centi-seconds we divide
        // by 100 to get 0.00000194 - THUS THE DEGRADATION RATE OF PROTEIN IS THIS

        double concentration = agent.getBody().getExtracellularConcentration("arabinose");
        double k2 = 10000;
        k2C = k2 * concentration;

        // rate of change of a, b: protein translated from LuxI, sfGFP respectively
        dy[0] = rbs * ((k1 + k2C)/(1+ k1 + k2C + k3C)) - deltaS;
        dy[1] = rbs * ((k1 + k2C)/(1+ k1 + k2C + k3C)) - deltaS;

        return dy;
    }

    /** Initial conditions for the ODE system **/
    public ArrayList<iState> getInitialStates() {
        ArrayList<iState> genes = new ArrayList<>();

        // create the relevant genes and their initial protein concentrations
        genes.add(new Species("luxI", "gene", 1.0));
        genes.add(new Species("sfGFP", "gene", 1.0));

        return genes;
    }
}
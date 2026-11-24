package simbiotics.library.behaviour.grn.examples;

/**
 * Created by jonny on 31/10/15.
 */

import simbiotics.plugs.base.Species;
import simbiotics.plugs.interfaces.iState;
import simbiotics.library.behaviour.grn.systems.DifferentialGRNSimple;
import simbiotics.core.engine.Constants;

import java.util.ArrayList;


/**
 * Created by jonny on 31/10/15.
 */
public class ProductionGRN extends DifferentialGRNSimple {

    public ProductionGRN getCopy(){
        return new ProductionGRN();
    }

    /** Derivative system - the equations **/
    public double[] derivativeSystem(double x, double[] y){
        double[] dy = new double[species_ids.length];
        double dt = Constants.get("TIME_STEP");

        // DEFINE CONSTANTS
        double v1 = 50.0;
        double k1 = 0.001;
        double k2 = 10;
        double k3 = 10;

        // SOLVE THE SYSTEM
        dy[0] = dt * (v1 * (y[1] / (y[1] + k1))) - (k2 * y[0]);
        dy[1] = dt * -k3 * y[1];
        return dy;
    }

    /** Initial conditions for the ODE system **/
    public ArrayList<iState> getInitialStates(){
        ArrayList<iState> species = new ArrayList<>();

        // create the relevant genes and their initial protein concentrations
        species.add(new Species("E_primer", "component", 0.0));
        species.add(new Species("E_primer_inducer", "chemical", 0.0));

        return species;
    }
}


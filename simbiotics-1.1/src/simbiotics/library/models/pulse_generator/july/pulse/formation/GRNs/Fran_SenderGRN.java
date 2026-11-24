package simbiotics.library.models.pulse_generator.july.pulse.formation.GRNs;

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
public class Fran_SenderGRN extends DifferentialGRNSimple {

    public Fran_SenderGRN getCopy(){
        return new Fran_SenderGRN();
    }

    /** Derivative system - the equations **/
    public double[] derivativeSystem(double x, double[] y){
        double[] dy = new double[species_ids.length];
        double dt = Constants.get("TIME_STEP");

        // DEFINE CONSTANTS
        double velocity_constant = 1000.0;
        double degradation_constant = 0.5;

        // SOLVE THE SYSTEM
        dy[0] = dt * velocity_constant - (degradation_constant * y[0]);
        return dy;
    }

    /** Initial conditions for the ODE system **/
    public ArrayList<iState> getInitialStates() {
        ArrayList<iState> species = new ArrayList<>();

        // create the relevant genes and their initial protein concentrations
        species.add(new Species("AHL", "chemical", 0.0));

        return species;
    }
}
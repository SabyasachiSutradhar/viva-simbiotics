package simbiotics.library.behaviour.grn.examples;

/**
 * Created by jonny on 31/10/15.
 */

import simbiotics.plugs.base.Species;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.plugs.interfaces.iState;
import simbiotics.library.behaviour.grn.systems.DifferentialGRNSimple;
import simbiotics.core.engine.Constants;
import simbiotics.utils.tools.Cloner;

import java.util.ArrayList;


/**
 * Created by jonny on 31/10/15.
 */
public class SynthesizingGRN extends DifferentialGRNSimple {

    public String chemical_id = "";
    public double velocity_constant = 1.0;
    public double degradation_constant = 0.0;

    public SynthesizingGRN(){}
    public SynthesizingGRN(String chemical_id){
        this.chemical_id = chemical_id;
    }

    public iBehaviour getCopy(){
        SynthesizingGRN grn = new SynthesizingGRN();
        grn.chemical_id = chemical_id;
        grn.velocity_constant = velocity_constant;
        grn.degradation_constant = degradation_constant;
        return Cloner.cloneBehaviour(grn, this);
    }

    /** Derivative system - the equations **/
    public double[] derivativeSystem(double x, double[] y){
        double[] dy = new double[species_ids.length];
        double dt = Constants.get("TIME_STEP");

        // SOLVE THE SYSTEM
        dy[0] = dt * velocity_constant;// - (degradation_constant * y[0]);
        return dy;
    }

    /** Initial conditions for the ODE system **/
    public ArrayList<iState> getInitialStates(){
        ArrayList<iState> species = new ArrayList<>();

        // create the relevant genes and their initial protein concentrations
        double value = agent.getBody().getIntracellularChemicals().get(chemical_id) != null ?
                agent.getBody().getIntracellularChemicals().get(chemical_id).getFutureQuantity() : 0.0;
        species.add(new Species(chemical_id, "chemical", value));

        return species;
    }
}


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
public class ReactionGRN extends DifferentialGRNSimple {

    public String reactant_id = "";
    public String product_id = "";

    // DEFINE CONSTANTS
    public double v1 = 50.0;
    public double k1 = 0.001;
    public double k2 = 10;

    public ReactionGRN(){}
    public ReactionGRN(String reactant_id, String product_id, double v1){
        this.reactant_id = reactant_id;
        this.product_id = product_id;
        this.v1 = v1;
    }
    public iBehaviour getCopy(){
        ReactionGRN grn = new ReactionGRN();
        grn.reactant_id = reactant_id;
        grn.product_id = product_id;
        grn.k1 = k1;
        grn.k2 = k2;
        grn.v1 = v1;
        return Cloner.cloneBehaviour(grn, this);
    }

    /** Derivative system - the equations **/
    public double[] derivativeSystem(double x, double[] y){
        double[] dy = new double[species_ids.length];
        double dt = Constants.get("TIME_STEP");


        // SOLVE THE SYSTEM
        dy[0] = dt * (v1 * y[1]);
        dy[1] = dt * -(v1 * y[1]);
        return dy;
    }

    /** Initial conditions for the ODE system **/
    public ArrayList<iState> getInitialStates(){
        ArrayList<iState> species = new ArrayList<>();

        // create the relevant genes and their initial protein concentrations
        species.add(new Species(product_id, "chemical", 0.0));
        species.add(new Species(reactant_id, "chemical", 0.0));

        return species;
    }
}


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
public class GrowthGRN extends DifferentialGRNSimple {

    public double max_rate = 0;
    public double half_saturation = 0;
    public double maintenance = 0;
    public double consumption_rate = 0;
    public String chemical_id = "2";

    /** Constructors **/
    public GrowthGRN(String chemical_id, double max_rate, double half_saturation, double maintenance, double consumption_rate){
        super();
        this.chemical_id = chemical_id;
        this.max_rate = max_rate;
        this.half_saturation = half_saturation;
        this.maintenance = maintenance;
        this.consumption_rate = consumption_rate;
    }
    public GrowthGRN getCopy(){
        return new GrowthGRN(chemical_id, max_rate, half_saturation, maintenance, consumption_rate);
    }

    /** Derivative system - the equations **/
    public double[] derivativeSystem(double x, double[] y){
        double[] dy = new double[species_ids.length];
        double monod = (y[1] / (half_saturation + y[1]));
        dy[0] = (max_rate * (monod)) - maintenance;
        dy[1] = -consumption_rate * monod;
        return dy;
    }

    /** Initial conditions for the ODE system **/
    public ArrayList<iState> getInitialStates() {
        ArrayList<iState> genes = new ArrayList<>();

        // create the relevant genes and their initial protein concentrations
        genes.add(new Species("da_mass", "mass", agent.getBody().getMass()));
        genes.add(new Species(chemical_id, "chemical", 0));

        return genes;
    }
}
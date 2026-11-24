package simbiotics.library.models.casestudies.gro;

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
public class gro_CompetitionGRN extends DifferentialGRNSimple {

    public double max_rate = 0;
    public double half_saturation = 0;
    public double consumption_rate = 0;
    public double maintenance = 0;
    public double base_production_rate = 0;
    public String reactant_id = "";
    public String product_id = "";

    /** Constructors **/
    public gro_CompetitionGRN(String reactant_id, String product_id, double max_rate, double half_saturation, double consumption_rate, double production_rate, double maintenance){
        super();
        this.reactant_id = reactant_id;
        this.product_id = product_id;
        this.max_rate = max_rate;
        this.half_saturation = half_saturation;
        this.consumption_rate = consumption_rate;
        this.base_production_rate = production_rate;
        this.maintenance = maintenance;
    }
    public gro_CompetitionGRN getCopy(){
        return new gro_CompetitionGRN(reactant_id, product_id, max_rate, half_saturation, consumption_rate, base_production_rate, maintenance);
    }

    /** Derivative system - the equations **/
    public double[] derivativeSystem(double x, double[] y){
        double[] dy = new double[species_ids.length];

        double monod = (y[1] / (half_saturation + y[1]));
        dy[0] = max_rate - (max_rate * (monod)) - maintenance;
        dy[1] = -consumption_rate * monod;
        dy[2] = base_production_rate;
        return dy;
    }

    /** Initial conditions for the ODE system **/
    public ArrayList<iState> getInitialStates() {
        ArrayList<iState> genes = new ArrayList<>();

        // create the relevant genes and their initial protein concentrations
        genes.add(new Species("da_mass", "mass", agent.getBody().getMass()));
        genes.add(new Species(reactant_id, "chemical", 0));
        genes.add(new Species(product_id, "chemical", 0));

        return genes;
    }
}
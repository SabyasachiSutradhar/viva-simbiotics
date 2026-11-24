package simbiotics.library.models.pulse_generator.july.pulse.formation.GRNs;

/**
 * Created by jonny on 31/10/15.
 */

import simbiotics.plugs.base.Species;
import simbiotics.plugs.interfaces.iState;
import simbiotics.library.behaviour.grn.systems.DifferentialGRNSimple;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;

import java.util.ArrayList;


/**
 * Created by jonny on 31/10/15.
 */
public class FORM_SenderGRN extends DifferentialGRNSimple {

    public boolean noise = false;
    public double noise_amount = 1000.0;

    public double velocity_constant = 1000.0;
    public double degradation_constant = 0.5;

    public FORM_SenderGRN(){
        super("form_sender_grn");
    }

    public FORM_SenderGRN(double velocity_constant, double degradation_constant){
        this();
        this.velocity_constant = velocity_constant;
        this.degradation_constant = degradation_constant;
    }

    public FORM_SenderGRN getCopy(){
        return new FORM_SenderGRN(velocity_constant, degradation_constant);
    }

    /** Derivative system - the equations **/
    public double[] derivativeSystem(double x, double[] y){
        double[] dy = new double[species_ids.length];
        double dt = Constants.get("TIME_STEP");

        if(noise){
            velocity_constant = Maths.deviate(velocity_constant, noise_amount);
            degradation_constant = Maths.deviate(degradation_constant, noise_amount);
        }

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
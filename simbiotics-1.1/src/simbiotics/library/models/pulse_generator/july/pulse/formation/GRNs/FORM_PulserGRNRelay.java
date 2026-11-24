package simbiotics.library.models.pulse_generator.july.pulse.formation.GRNs;

/**
 * Created by jonny on 31/10/15.
 */

import simbiotics.plugs.base.Species;
import simbiotics.plugs.interfaces.iState;
import simbiotics.library.behaviour.grn.systems.DifferentialGRNSimple;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;

import java.awt.*;
import java.util.ArrayList;


/**
 * Created by jonny on 31/10/15.
 */
public class FORM_PulserGRNRelay extends DifferentialGRNSimple {

    public boolean noise = false;
    public double noise_amount = 0.1;

    public String inducer_id = "AHL";
    public double gfp_factor = 20000;

    public double k1 = 0.2; // protein translation (nil -> LuxR)
    public double k2 = 0.01; // protein degradation (LuxR -> nil)
    public double k3 = 1.0; // protein activation rate (LuxR + AHL -> LuxRAHL)
    public double k4 = 0.001; // activated protein degradation (LuxRAHL -> nil)

    public double v1 = 0.2; // gfp production
    public double k6 = 10; // gfp degradation
    public double k7 = 0.1; // affinity between activated protein and gfp gene (activated protein binding to GFP promoter - michealis menten)

    public double v2 = 0.17; // CI production
    public double k8 = 0.001; // affinity between repressor (CI) and gfp gene
    public double k10 = 0.001; // AHL degradation rate

    /** Constructors and copy **/
    public FORM_PulserGRNRelay(){
        super("form_pulser_grn");
    }
    public FORM_PulserGRNRelay(String inducer_id){
        super("form_pulser_grn");
        this.inducer_id = inducer_id;
    }
    public FORM_PulserGRNRelay(boolean noise, double noise_amount, double k1, double k2, double k3, double k4, double v1, double k6, double k7, double v2, double k8, double k10){
        this();
        this.noise = noise;
        this.noise_amount = noise_amount;
        this.k1 = k1;
        this.k2 = k2;
        this.k3 = k3;
        this.k4 = k4;
        this.v1 = v1;
        this.k6 = k6;
        this.k7 = k7;
        this.v2 = v2;
        this.k8 = k8;
        this.k10 = k10;
    }

    public FORM_PulserGRNRelay getCopy(){
        FORM_PulserGRNRelay relay = new FORM_PulserGRNRelay(noise, noise_amount, k1, k2, k3, k4, v1, k6, k7, v2, k8, k10);
        relay.inducer_id = inducer_id;
        return relay;
    }

    /** Run the QuorumOscillator **/
    public void run(){
        // integrate
        super.run();

        // calculate the green-ness bros
        int green = (int)(y[4] * gfp_factor);

        // bound green between 0 and 255
        green = green > 255 ? 255 : green < 0 ? 0 : green;

        // set that cell colour maaayn!
        agent.setColor(new Color(0, green, 0, 150));
    }

    /** Derivative system - the equations **/
    public double[] derivativeSystem(double x, double[] y){
        double[] dy = new double[species_ids.length];
        double dt = Constants.get("TIME_STEP");

        // ADD NOISE TO CONSTANTS
        if(noise){
            k1 = Maths.deviate(k1, noise_amount);
            k2 = Maths.deviate(k2, noise_amount);
            k3 = Maths.deviate(k3, noise_amount);
            k4 = Maths.deviate(k4, noise_amount);
            k6 = Maths.deviate(k6, noise_amount);
            k7 = Maths.deviate(k7, noise_amount);
            k8 = Maths.deviate(k8, noise_amount);
            v1 = Maths.deviate(v1, noise_amount);
            v2 = Maths.deviate(v2, noise_amount);
        }

        dy[1] = dt * ((k1) - (y[1] * k2));                         // proteinLuxR (prod & deg)
        dy[2] = dt * (-(y[2] * k10) + (2 * v1 * y[6]));                // AHL
        dy[3] = dt * ((k3 * y[1] * y[2]) - (y[3] * k4));           // protein activation (LuxR & AHL)
        dy[4] = dt * ((v1 * y[3] / (y[3] + k7)) * (1 / ((1 + (y[5] / k8)))) - (y[4] * k6));    // GFP (prod & deg)
        dy[5] = dt * ((v2 * y[3] / (y[3] + k7)) - (y[5] * k6));    // CI (prod & deg)
        dy[6] = dt * ((v1 * y[3] / (y[3] + k7)) - (y[5] * k6));    // LuxI (prod & deg)

        return dy;
    }

    /** Initial conditions for the ODE system **/
    public ArrayList<iState> getInitialStates() {
        ArrayList<iState> states = new ArrayList<>();

        // create the relevant genes and their initial protein concentrations
        states.add(new Species("geneLuxR", "gene", 1.0));
        states.add(new Species("proteinLuxR", "protein", 0.0));
        states.add(new Species(inducer_id, "chemical", 0.0));
        states.add(new Species("LuxRAHL", "complex", 0.0));
        states.add(new Species("GFP", "protein", 0.0));
        states.add(new Species("CI", "protein", 0.0));
        states.add(new Species("LuxI", "protein", 0.0));

        return states;
    }
}
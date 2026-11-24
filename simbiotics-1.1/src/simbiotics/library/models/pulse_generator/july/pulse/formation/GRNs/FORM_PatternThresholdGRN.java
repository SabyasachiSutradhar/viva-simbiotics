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
import java.util.HashMap;


/**
 * Created by jonny on 31/10/15.
 */
public class FORM_PatternThresholdGRN extends DifferentialGRNSimple {

    public double v1 = 0.001; // max velocity of R1 and R2 production
    public double v2 = 0.01; // max velocity of F1 and F2 production
    public double v3 = 0.01; // max velocity of P1 and P2
    public double v4 = 0.001; // max velocity of Rep1 and Rep2
    public double kp = 1e-10; // signal production rate
    public double kd = 0.01; // decay rate
    public double kc = 0.001; // complex formation rate (activation or R1 and R2)
    public double ki = 1e-22; // lower = faster inhibition (HALF SATURATION FOR INHIBITION)
    public double km = 1e-22; // lower = faster activation (HALF SATURATION FOR ACTIVATION)
    public double e = 0;

    public double threshold = 1e-25;

    public double r_decay = 10;
    public double s_decay = 0.001;

    public double colour_factor = 1e10;

    public FORM_PatternThresholdGRN getCopy(){
        FORM_PatternThresholdGRN grn = new FORM_PatternThresholdGRN();
        grn.v1 = v1;
        grn.v2 = v2;
        grn.v3 = v3;
        grn.v4 = v4;
        grn.kp = kp;
        grn.kc = kc;
        grn.ki = ki;
        grn.km = km;
        grn.e = e;
        grn.threshold = threshold;
        grn.r_decay = r_decay;
        grn.s_decay = s_decay;
        grn.colour_factor = colour_factor;
        return grn;
    }

    /** Run the QuorumOscillator **/
    public void run(){
        // integrate
        super.run();

        // current f1 and f2 values
        double f1 = (double) agent.getState("F1").getValue();
        double f2 = (double) agent.getState("F2").getValue();

        // limit
        if(f1 > (f2 * 1000))
            f2 = 0;
        if(f2 > (f1 * 1000))
            f1 = 0;

        // calculate the green-ness bros
        int green = (int)(f1 * colour_factor);                   // TRY [1e13 -> 1e15]
        green = green > 255 ? 255 : green < 0 ? 0 : green;

        // calculate the red-ness bros
        int red = (int)(f2 * colour_factor);                     // TRY [1e13 -> 1e15]
        red = red > 255 ? 255 : red < 0 ? 0 : red;

        // set that cell colour maaayn!
        agent.setColor(new Color(red, green, 0, 150));
    }

    HashMap<String, Double> values;

    /** Store gene data in y array for integration **/
    public double[] updateSpecies(double[] y, ArrayList<iState> states){
        values = new HashMap<>();

        for(int i = 0; i < species_ids.length; i++){
            iState state = agent.getState(species_ids[i]);

            // if it's a chemical species, ensure it is synchronised with the intracellular quantity
            if(state.getStateType().equals("chemical")){
                y[i] = agent.getBody().getIntracellularChemicals().get(state.getStateId()).getQuantity();
                state.setValue(y[i]);
                state.update();
            }else{
                y[i] = (double)state.getValue();
            }
            values.put(state.getStateId(), y[i]);
        }
        return y;
    }

    /** Update the genes **/
    public void updateCell(double[] y, ArrayList<iState> states){
        for(int i = 0; i < species_ids.length; i++){
            iState state = agent.getState(species_ids[i]);

            // if the chemical species, make sure to add the difference (y[i] - state.getData() [this is equal to new value - old value])
            // then add this difference (which is the amount which has been produced or consumed in the solver) to the intracellular quantity
            if(state.getStateType().equals("chemical")){
                agent.getBody().getIntracellularChemicals().get(state.getStateId()).addQuantity(y[i] - (double) state.getValue());
                //cell.getBody().getIntracellularChemicals().get(state.getId()).addQuantity(y[i] - values.get(state.getId()));
                //cell.getBody().getIntracellularChemicals().get(state.getId()).applyCalculations();
                state.setValue(agent.getBody().getIntracellularChemicals().get(state.getStateId()).getFutureQuantity());
                //state.setData(y[i]);
            }else{
                state.setValue(y[i]);
            }
        }
    }

    /** Derivative system - the equations **/
    public double[] derivativeSystem(double x, double[] y){
        double[] dy = new double[species_ids.length];
        double dt = Constants.get("TIME_STEP");



        double variation = 0.000;

        // R1
        dy[0] = dt * ((Maths.deviate(v1, variation) / (1 + ((y[5]) / ki))) - (r_decay * y[0]) - (kc * y[0] * y[8]));
        // R2
        dy[1] = dt * ((Maths.deviate(v1, variation) / (1 + ((y[4]) / ki))) - (r_decay * y[1]) - (kc * y[1] * y[9]));
        // F1
        dy[6] = dt * ((Maths.deviate(v2, variation) * (y[10] / (y[10] + km))) * (1 / (1 + (y[5] / ki))) - (kd * y[6]));
        // F2
        dy[7] = dt * ((Maths.deviate(v2, variation) * (y[11] / (y[11] + km))) * (1 / (1 + (y[4] / ki))) - (kd * y[7]));
        // R1act
        if(y[8] > threshold)
            dy[10] = dt * ((Maths.deviate(kc, variation) * y[0] * y[8]) - (kd * y[10]));
        else
            dy[10] = dt * -kd * y[10];

        // R2act
        if(y[9] > threshold)
            dy[11] = dt * ((Maths.deviate(kc, variation) * y[1] * y[9]) - (kd * y[11]));
        else
            dy[11] = dt * -kd  * y[11];

        // Rep1
        dy[4] = dt * ((Maths.deviate(v4, variation) * (y[10] / (y[10] + km))) * (1 / (1 + (y[5] / ki))) - (kd * y[4]));
        // Rep2
        dy[5] = dt * ((Maths.deviate(v4, variation) * (y[11] / (y[11] + km))) * (1 / (1 + (y[4] / ki))) - (kd * y[5]));
        // P1
        dy[2] = dt * ((Maths.deviate(v3, variation) * (y[11] / (y[11] + km))) - (kd * y[2]) + e);
        // P2
        dy[3] = dt * ((Maths.deviate(v3, variation) * (y[10] / (y[10] + km))) - (kd * y[3]) + e);
        // S1
        dy[8] = dt * ((Maths.deviate(kp, variation) * y[2]) - (s_decay * y[8]) - (kc * y[0] * y[8]));
        // S2
        dy[9] = dt * ((Maths.deviate(kp, variation) * y[3]) - (s_decay * y[9]) - (kc * y[1] * y[9]));

        return dy;
    }

    /** Initial conditions for the ODE system **/
    public ArrayList<iState> getInitialStates() {
        ArrayList<iState> species = new ArrayList<>();

        species.add(new Species("R1", "receptor", 0.0));    // 0
        species.add(new Species("R2", "receptor", 0.0));    // 1
        species.add(new Species("P1", "gene", 0.0));        // 2
        species.add(new Species("P2", "gene", 0.0));        // 3
        species.add(new Species("Rep1", "gene", 0.0));      // 4
        species.add(new Species("Rep2", "gene", 0.0));      // 5
        species.add(new Species("F1", "gene", 0.0));        // 6
        species.add(new Species("F2", "gene", 0.0));        // 7
        species.add(new Species("S1", "chemical", 0.0));    // 8
        species.add(new Species("S2", "chemical", 0.0));    // 9
        species.add(new Species("R1act", "receptor", 0.0)); // 10
        species.add(new Species("R2act", "receptor", 0.0)); // 11

        return species;
    }
}

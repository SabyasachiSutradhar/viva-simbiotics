package simbiotics.verification.ode;

import simbiotics.plugs.base.Species;
import simbiotics.plugs.interfaces.iState;
import simbiotics.library.behaviour.grn.systems.DifferentialGRNSimple;
import simbiotics.core.engine.Constants;

import java.util.ArrayList;

/**
 * Created by jonny on 29/11/17.
 */

public class VER_ODE_grn extends DifferentialGRNSimple {

        /** Constructors **/
        public VER_ODE_grn(){
            super();
        }
        public VER_ODE_grn getCopy(){
            return new VER_ODE_grn();
        }

        /** Derivative system - the equations **/
        public double[] derivativeSystem(double x, double[] y){
            double[] dy = new double[species_ids.length];

            double dt = Constants.get("TIME_STEP");
            double k1 = 0.1;
            double k2 = 0.05;

            dy[0] = -(y[0] * k1);
            dy[1] = ((y[0] * k1) - y[1] * k2);
            dy[2] = (y[1] * k2);


            return dy;
        }

        /** Initial conditions for the ODE system **/
        public ArrayList<iState> getInitialStates() {
            ArrayList<iState> states = new ArrayList<>();

            // create the relevant genes and their initial protein concentrations
            states.add(new Species("S1", "state", 100));
            states.add(new Species("S2", "state"));
            states.add(new Species("S3", "state"));

            return states;
        }
    }
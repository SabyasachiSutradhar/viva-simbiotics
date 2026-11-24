/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.utils.maths.odes;

public class OdeSolver {

    public static double[] rungeKutta45(OdeSystem odes, double t, double[] y, double dt){
        int num_eq = odes.getNumberOfSpecies();
        double[] dydx = new double[num_eq];
        double[] y_new = new double[num_eq];
        double[] k1 = new double[num_eq];
        double[] k2 = new double[num_eq];
        double[] k3 = new double[num_eq];
        double[] k4 = new double[num_eq];

        dydx = odes.derivativeSystem(t, y);
        for(int i = 0; i < num_eq; i++)
            k1[i] = dt * dydx[i];
        for(int i = 0; i < num_eq; i++)
            y_new[i] = y[i] + 0.5 * k1[i];
        dydx = odes.derivativeSystem(t + 0.5 * dt, y_new);
        for(int i = 0; i < num_eq; i++)
            k2[i] = dt * dydx[i];
        for(int i = 0; i < num_eq; i++)
            y_new[i] = y[i] + 0.5 * k2[i];
        dydx = odes.derivativeSystem(t + 0.5 * dt, y_new);
        for(int i = 0; i < num_eq; i++)
            k3[i] = dt * dydx[i];
        for(int i = 0; i < num_eq; i++)
            y_new[i] = y[i] + k3[i];
        dydx = odes.derivativeSystem(t + dt, y_new);
        for(int i = 0; i < num_eq; i++)
            k4[i] = dt * dydx[i];
        for(int i = 0; i < num_eq; i++)
            y[i] += k1[i] / 6 + k2[i] / 3 + k3[i] / 3 + k4[i] / 6;

        return y;
    }

    public static double[] euler(OdeSystem odes, double t, double[] y, double dt){
        int numEq = odes.getNumberOfSpecies();
        double[] dydx = odes.derivativeSystem(t, y);

        for(int i = 0; i < numEq; i++)
            y[i] += dt * dydx[i];

        return y;
    }

    public static double[] rungeKutta23(OdeSystem odes, double t, double[] y, double dt){
        int num_eq = odes.getNumberOfSpecies();
        double[] dydx = new double[num_eq];
        double[] y_new = new double[num_eq];
        double[] k1 = new double[num_eq];
        double[] k2 = new double[num_eq];

        dydx = odes.derivativeSystem(t, y);
        for(int i = 0; i < num_eq; i++)
            k1[i] = dt * dydx[i];

        for(int i = 0; i < num_eq; i++)
            y_new[i] = y[i] + 0.5 * k1[i];

        dydx = odes.derivativeSystem(t + 0.5 * dt, y_new);
        for(int i = 0; i < num_eq; i++)
            k2[i] = dt * dydx[i];


        for(int i = 0; i < num_eq; i++)
            y[i] += k2[i];


        return y;
    }


}

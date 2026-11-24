/* Copyright (C) 2016-2017  Jonathan Naylor
School of Computing Science, Newcastle University

This file is part of the Simbiotics simulation platform.

This program is free software: you can redistribute it and/or modify it
under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

This program is distributed in the hope that it will be useful, but
WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
more details: http://www.gnu.org/licenses/gpl.html */

package simbiotics.library.behaviour.grn.examples;

/**
 * Created by jonny on 31/10/15.
 */

import simbiotics.plugs.base.State;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iState;
import simbiotics.library.behaviour.grn.systems.DifferentialGRNSimple;
import simbiotics.library.behaviour.grn.genes.ProteinData;

import java.awt.*;
import java.util.ArrayList;


/**
 * Created by jonny on 31/10/15.
 */
public class CharlesGRNMembrane extends DifferentialGRNSimple {

    /** Constructors **/
    public CharlesGRNMembrane(){
        super();
    }
    public CharlesGRNMembrane getCopy(){
        return new CharlesGRNMembrane();
    }

    public void install(iAgent cell){

    }

    /** Run the QuorumOscillator **/
    public void run(){
        // integrate
        super.run();

        // calculate the green-ness bros
        int green = (int)((ProteinData) agent.getState("sfGFP").getValue()).protein * 2;

        // bound green between 0 and 255
        green = green > 255 ? 255 : green < 0 ? 0 : green;

        // set that cell colour maaayn!
        agent.setColor(new Color(100, green, 100, 150));
    }

    /** Update the genes **/
    public void updateGenes(double[] y, ArrayList<iState> genes){
        for(int i = 0; i < genes.size(); i++)
            ((ProteinData)genes.get(i).getValue()).protein = y[i];
    }

    /** Store gene data in y array for integration **/
    public double[] populateY(double[] y, ArrayList<iState> genes){
        for(int i = 0; i < genes.size(); i++)
            y[i] = ((ProteinData)genes.get(i).getValue()).protein;
        return y;
    }

    /** Derivative system - the equations **/
    public double[] derivativeSystem(double x, double[] y){
        double[] dy = new double[species_ids.length];

        double concentration = agent.getBody().getIntracellularConcentration("arabinose");

        double k1 = 0.009,              // promoter open state
               k2C = 37.5,              // promoter active state (AraC and arabinose)
               k3C = 3.4,               // promoter inactive state (AraC only)
               rbs = 1,                 // ribosome binding site strength
               deltaS = 0.00000194;     // protein molecule degradation over time, half-life is 40-45 minutes (so 42 mins) [per hour]

        // since the protein has a half-life of 42 minutes, but the simulation timestep is in centi-seconds (0.01s)
        // then we must scale the constant - so 42/60 gets our rate per hour (0.7), we then find it in minutes by dividng by 60
        // to get 0.0116, then we find it in seconds by dividing by 60 to get 0.000194, and to find it in centi-seconds we divide
        // by 100 to get 0.00000194 - THUS THE DEGRADATION RATE OF PROTEIN IS THIS

        double k2 = 10000;
        k2C = k2 * concentration;

        // rate of change of a, b: protein translated from LuxI, sfGFP respectively
        dy[0] = rbs * ((k1 + k2C)/(1+ k1 + k2C + k3C)) - deltaS;
        dy[1] = rbs * ((k1 + k2C)/(1+ k1 + k2C + k3C)) - deltaS;

        return dy;
    }

    /** Initial conditions for the ODE system **/
    public ArrayList<iState> getInitialStates() {
        ArrayList<iState> genes = new ArrayList<>();

        // create the relevant genes and their initial protein concentrations
        genes.add(new State("luxI", "gene", new ProteinData(1.0)));
        genes.add(new State("sfGFP", "gene", new ProteinData(1.0)));

        return genes;
    }
}
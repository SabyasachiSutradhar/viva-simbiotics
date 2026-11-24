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

package simbiotics.library.behaviour.membrane;

import simbiotics.plugs.base.Behaviour;

/**
 * Created by jonny on 30/06/15.
 */
public class Toxicity extends Behaviour {

    public String chemical_id = "";
    public double threshold = 0;
    private boolean kill_cell = false;

    /** Toxicty Constructor and copy **/
    public Toxicity(){
        super("toxicity");
    }
    public Toxicity(String chemical_id, double threshold){
        this();
        this.chemical_id = chemical_id;
        this.threshold = threshold;
    }
    public Toxicity getCopy() {
        Toxicity toxicity = new Toxicity();
        toxicity.behaviour_id = behaviour_id;
        toxicity.inheritance_probability = inheritance_probability;
        toxicity.threshold = threshold;
        toxicity.chemical_id = chemical_id;
        return toxicity;
    }

    /** Run the module's calculations **/
    public void run(){
        if(agent.getBody().getExtracellularConcentration(chemical_id) > threshold)
            kill_cell = true;
    }

    /** Apply the calculations **/
    public void apply(){
        if(kill_cell){
            System.out.println("Toxicity.apply() : Cell death");
            agent.kill();
        }
    }
}

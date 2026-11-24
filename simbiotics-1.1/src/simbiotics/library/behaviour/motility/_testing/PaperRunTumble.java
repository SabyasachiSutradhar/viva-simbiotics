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

package simbiotics.library.behaviour.motility._testing;

import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iBehaviour;

/**
 * Created by jonny on 30/06/15.
 */
public class PaperRunTumble extends Behaviour {

    String chemical_id;
    double[] previous_concs;
    double current_conc;
    int memory = 2;

    /** Constructor(s) and copy **/
    public PaperRunTumble(String chemical_id){
        this.behaviour_type = "flagellar";
        this.chemical_id = chemical_id;
        this.previous_concs = new double[memory];
    }
    public iBehaviour getCopy(){
        return new PaperRunTumble(chemical_id);
    }

    public void run(){

        //store concnetrations
        for(int i = 0; i < previous_concs.length-1; i++)
            previous_concs[i] = previous_concs[i+1];
        previous_concs[previous_concs.length-1] = current_conc;
        current_conc = agent.getBody().getExtracellularConcentration(chemical_id);

        double total = 0;
        for(int i = 0; i < memory; i++)
            total += previous_concs[i] - current_conc;

        double mu = (1 / memory) * total;
        System.out.println("MU: " + mu);
    }

    public void apply(){

    }


}

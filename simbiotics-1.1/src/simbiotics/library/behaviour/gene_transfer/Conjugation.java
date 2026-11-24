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

package simbiotics.library.behaviour.gene_transfer;

import simbiotics.library.agents.Cell;
import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.engine.Constants;
import simbiotics.utils.tools.Cloner;

/**
 * Created by jonny on 30/06/15.
 */
public class Conjugation extends Behaviour {

    public String gene_id = "";
    public double rate = 0; // probability of a conjugation event upon collision

    /** Conjugation Constructor(s) **/
    public Conjugation(){
        super("conjugation");
    }
    public Conjugation(String gene_id){
        this();
        this.gene_id = gene_id;
        this.rate = Constants.get("P_CONJUGATION");
    }
    public Conjugation(String gene_id, double rate){
        this();
        this.gene_id = gene_id;
        this.rate = rate;
    }
    @Override
    public iBehaviour getCopy() {
        return Cloner.cloneBehaviour(new Conjugation(gene_id, rate), this);
    }

    public void apply(){

    }

    /** Run the module at each iteration **/
    public void run() {
        Geometry o1 = agent.getBody().getParentGeometry();

        // step through all physical objects that this is in contact with
        for(Geometry o2: o1.getContactingGeometries()){
            // check the geometry is a cell
            if(!o2.getAgent().getType().equals("cell"))
                continue;

            if(Math.random() < rate * Constants.get("TIME_STEP"))
                conjugate(o2.<Cell> getAgentCasted());
        }
    }

    /** Conjugation from this to Cell c2 **/
    public void conjugate(Cell c2){
        if(!agent.getState(gene_id).isActive()){
            boolean they_have_gene = c2.getStates().getState(gene_id).isActive();
            if(they_have_gene)
                agent.getState(gene_id).setActive(true);
            return;
        }
        c2.getStates().getState(gene_id).setActive(agent.getState(gene_id).isActive());
    }

}

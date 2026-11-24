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

package simbiotics.library.links.complex;

import simbiotics.library.structures.Pair;
import simbiotics.core.objects.PhysicalBond;
import simbiotics.plugs.base.Geometry;
import simbiotics.library.agents.Cell;
import simbiotics.library.links.basic.BindBehaviourActivityToState;

import java.util.ArrayList;

public class VariableChanger extends BindBehaviourActivityToState {

    String field;
    Object value;

    public VariableChanger(){
        super("variable_changer");
    }

    public VariableChanger(String behaviour_id, String state_id){
        super("variable_changer");
        this.behaviour_id = behaviour_id;
        this.state_id = state_id;
    }

    public VariableChanger(Pair state_behaviour, Pair field_value){
        super("variable_changer");
        this.behaviour_id = (String)state_behaviour.getValue();
        this.state_id = (String)state_behaviour.getKey();
        this.field = (String)field_value.getKey();
        this.value = field_value.getValue();
    }

    public VariableChanger getCopy(){
        return new VariableChanger(new Pair(state_id, behaviour_id), new Pair(field, value));
    }

    public void update(){
        if(!state.isActive())
            return;

        try{
            behaviour.getClass().getDeclaredField(field).set(behaviour, value);

        }catch(IllegalAccessException e){
            e.printStackTrace();
        }catch(NoSuchFieldException e){
            e.printStackTrace();
        }
    }

    public boolean hasSessilePartner(ArrayList<PhysicalBond> bonds){
        for(PhysicalBond bond : bonds){
            Geometry bond_partner = bond.getOppositeGeometry(behaviour.getAgent().getBody().getParentGeometry());

            if(bond_partner.getAgent().getType().equals("eps"))
                continue;
            Cell partner = (Cell) bond_partner.getAgent();

            if(partner == null)
                continue;
            if(partner.getState("SESSILE").isActive())
                return true;
        }
        return false;
    }

}
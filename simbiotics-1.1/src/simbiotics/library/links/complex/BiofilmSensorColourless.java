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

import simbiotics.core.objects.PhysicalBond;
import simbiotics.plugs.base.Geometry;
import simbiotics.library.agents.Cell;
import simbiotics.library.links.basic.BindBehaviourActivityToState;

import java.util.ArrayList;

public class BiofilmSensorColourless extends BindBehaviourActivityToState {

        public BiofilmSensorColourless(){
            super("biofilm_sensor");
        }
        public BiofilmSensorColourless(String behaviour_id, String state_id){
            super("biofilm_sensor");
            this.behaviour_id = behaviour_id;
            this.state_id = state_id;
        }

        public void update(){

            if(hasSessilePartner(behaviour.getAgent().getBody().getPhysicalBonds()))
                state.setActive(true);
            else
                state.setActive(false);

        }

        public boolean hasSessilePartner(ArrayList<PhysicalBond> bonds){
            for(PhysicalBond bond : bonds){
                Geometry bond_partner = bond.getOppositeGeometry(behaviour.getAgent().getBody().getParentGeometry());

                if(bond_partner.getAgent().getType().equals("eps"))
                    continue;
                Cell partner = (Cell)bond_partner.getAgent();
                if(partner == null)
                    continue;
                if(partner.getState("SESSILE").isActive())
                    return true;
            }
            return false;
        }

        public BiofilmSensorColourless getCopy(){
            return new BiofilmSensorColourless(behaviour_id, state_id);
        }
}
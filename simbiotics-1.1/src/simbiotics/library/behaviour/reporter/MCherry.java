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

package simbiotics.library.behaviour.reporter;

import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.core.model.World;

import java.awt.*;

/**
 * Created by jonny on 30/06/15.
 */
public class MCherry extends Behaviour {

    // probability of a conjugation event upon collision
    private boolean previous_state;
    private boolean state_changed;
    private Color colour;

    private int alpha = 120;

    /** Conjugation Constructor(s) **/
    public MCherry(String species){
        previous_state = active;
        state_changed = false;
        colour = World.getInstance().getCellColour(species);
        setBehaviourType("m_cherry");
    }
    public MCherry(){
        previous_state = active;
        state_changed = false;
        colour = new Color(50, 50, 50, 100);
        setBehaviourType("m_cherry");
    }


    public void apply(){
        if(state_changed)
            agent.setColor(colour);
    }

    boolean fired=  false;
    /** Run the module at each iteration **/
    public void run(){
       // if(previous_state == active) return;

        if(fired)
            return;

        alpha += (Math.random() * 1);
        alpha = alpha > 255 ? 255 : alpha;

        if(active){
            colour = new Color(255, 33, 38, alpha);
            fired = true;
        }else
            colour = World.getInstance().getCellColour(agent.getAgentType());

        previous_state = active;
        state_changed = true;
    }

    /** Get a copy of this module **/
    @Override
    public iBehaviour getCopy() {
        MCherry mcherry = new MCherry();
        mcherry.behaviour_id = behaviour_id;
        mcherry.inheritance_probability = inheritance_probability;
        return mcherry;
    }
}

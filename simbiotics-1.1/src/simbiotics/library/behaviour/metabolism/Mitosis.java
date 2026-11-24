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

package simbiotics.library.behaviour.metabolism;

import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import simbiotics.library.morphologies.CapsularBody;
import simbiotics.library.links.triggers.base.Action;
import simbiotics.utils.maths.Maths;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Created by jonny on 09/02/17
 */
public class Mitosis extends Behaviour {


    protected boolean divide;
    protected boolean cocci;
    public String action_id = "";
    private Action action;


    /** Constructor(s) and copy **/
    public Mitosis(){
        super("mitosis");
        setActive(true);
    }
    public Mitosis(boolean cocci){
        this();
        this.cocci = cocci;
    }
    public Mitosis(boolean cocci, String action_id){
        this();
        this.cocci = cocci;
        this.action_id = action_id;
    }
    public Mitosis getCopy(){
        return new Mitosis(cocci, action_id);
    }

    /** Run this cell internal (store results for a synchronous update) **/
    public void run(){
        divide = false;
        if(cocci){
            if(agent.getVolumeOfActiveBiomass() >= Maths.volumeOfSphere(agent.getBody().getBirthDiameter() / 2) * 2)
                divide = true;
        }else{
            CapsularBody body = (CapsularBody) agent.getBody();
            if(body.getLength() >= (2 * body.getBirthLength() + (2 * body.getRadius())))
                divide = true;
        }
    }

    /** Update all of the cells synchronously **/
    public void apply(){
        if(!divide)
            return;
        agent.divide();
        if(action != null)
            action.execute();

    }

    public void setAgent(iAgent cell){
        super.setAgent(cell);
        if(!action_id.equals("")){
            action = World.getInstance().getAction(action_id);
            action.setAgent(agent);
            action.init();
        }

        if(cell.getBody() instanceof CapsularBody)
            cocci = false;
        else
            cocci = true;
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException{

    }

    @Override
    public void deserialize(DataInputStream is) throws IOException{

    }

    
}

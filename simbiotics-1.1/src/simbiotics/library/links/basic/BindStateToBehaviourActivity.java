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

package simbiotics.library.links.basic;

import simbiotics.plugs.base.Link;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iState;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Created by jonny on 23/01/16.
 */
public class BindStateToBehaviourActivity extends Link<iState, iBehaviour> {

    public String behaviour_id = "";
    public String state_id = "";
    public boolean inverted = false;

    protected iBehaviour behaviour;
    protected iState state;


    public BindStateToBehaviourActivity(){
        super("state_to_behaviour");
    }
    public BindStateToBehaviourActivity(String link_type){
        super(link_type);
    }
    public BindStateToBehaviourActivity(String state_id, String behaviour_id){
        this();
        this.behaviour_id = behaviour_id;
        this.state_id = state_id;
    }
    public BindStateToBehaviourActivity(String state_id, String behaviour_id, boolean inverted){
        this();
        this.behaviour_id = behaviour_id;
        this.state_id = state_id;
        this.inverted = inverted;
    }
    public BindStateToBehaviourActivity(String link_id, String link_type, String state_id, String behaviour_id, boolean inverted){
        this.behaviour_id = behaviour_id;
        this.state_id = state_id;
        this.link_id = link_id;
        this.link_type = link_type;
        this.inverted = inverted;
    }
    public BindStateToBehaviourActivity getCopy(){
        return new BindStateToBehaviourActivity(link_id, link_type, state_id, behaviour_id, inverted);
    }

    public void update(){
        behaviour.setActive(inverted ? !state.isActive() : state.isActive());
    }

    public void setA(String state_id){
        this.state_id = state_id;
    }
    public void setA(iState state) {
        this.state = state;
    }

    public void setB(String behaviour_id){
        this.behaviour_id = behaviour_id;
    }
    public void setB(iBehaviour behaviour) {
        this.behaviour = behaviour;
    }

    public iState getA() {
        return state;
    }
    public iBehaviour getB() {
        return behaviour;
    }

    public void setInverted(boolean invert){
        this.inverted = invert;
    }

    public boolean isInverted(){
        return inverted;
    }

    public void install(iAgent cell){
        behaviour = cell.getCellModuleByKey(behaviour_id);
        state = cell.getState(state_id);
        if(behaviour == null){
            behaviour = cell.getCellModule(behaviour_id);
            if(behaviour == null)
                System.out.println("StateToBehaviourLink.install() : Error! cell : " + cell + ", " + cell.getID() + " \tbehaviour null! [" + behaviour_id + "]");
        }
        if(state == null)
            System.out.println("StateToBehaviourLink.install() : Error! cell : " + cell + ", " + cell.getID() + " \tstate null! [" + state_id + "]");
    }


    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException{
        behaviour_id = is.readUTF();
        state_id = is.readUTF();
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException{
        os.writeUTF(behaviour_id);
        os.writeUTF(state_id);
    }
}

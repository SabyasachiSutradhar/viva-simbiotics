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
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iState;
import simbiotics.plugs.interfaces.iReaction;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Created by jonny on 23/01/16.
 */
public class ReactionLink extends Link<iState, iReaction> {

    private String id = "reaction_link";
    private String reaction_id;
    private String state_id;

    private iReaction reaction;
    private iState state;

    private boolean invert;

    public ReactionLink(){}
    public ReactionLink(boolean invert){
        this.invert = invert;
    }

    public ReactionLink(String reaction_id, String state_id, boolean invert){
        this.reaction_id = reaction_id;
        this.state_id = state_id;
        this.invert = invert;
    }

    public void update(){
        reaction.setActive(invert ? !state.isActive() : state.isActive());
    }

    public void setA(String state_id){
        this.state_id = state_id;
    }
    public void setA(iState state) {
        this.state = state;
    }

    public void setB(String reaction_id){
        this.reaction_id = reaction_id;
    }
    public void setB(iReaction reaction) {
        this.reaction = reaction;
    }

    public iState getA() {
        return state;
    }

    public iReaction getB() {
        return reaction;
    }

    public ReactionLink getCopy(){
        return new ReactionLink(reaction_id, state_id, invert);
    }


    public void install(iAgent cell){


      //??/////////////// FIX THE LINE OF CODE BELOW 







      //  reaction = cell.<iInternal> getCellModuleByKeyCasted("internal").getReaction(reaction_id);
        state = cell.getState(state_id);
    }

    public String getLinkId(){
        return id;
    }
    @Override
    public void serialize(DataOutputStream os) throws IOException{

    }

    @Override
    public void deserialize(DataInputStream is) throws IOException{

    }
}

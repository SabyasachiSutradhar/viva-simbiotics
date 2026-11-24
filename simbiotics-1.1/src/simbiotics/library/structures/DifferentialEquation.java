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

package simbiotics.library.structures;

import simbiotics.plugs.interfaces.iHaveMechanism;
import simbiotics.plugs.interfaces.iReaction;
import simbiotics.utils.maths.Maths;
import simbiotics.utils.resolvers.MechanismResolver;

import java.util.*;

/**
 * Created by jonny on 07/02/17.
 */
public class DifferentialEquation implements iHaveMechanism, iReaction {

    public String id = "";
    public boolean active = true;

    public String equation = "";
    private Set<String> variables_set;

    public DifferentialEquation(){
        MechanismResolver.add(this);
    }
    public DifferentialEquation(String id){
        this();
        this.id = id;
    }
    public DifferentialEquation getCopy(){
        DifferentialEquation complex_reaction = new DifferentialEquation(id);
        complex_reaction.active = active;
        complex_reaction.equation = equation;

        if(variables_set != null)
            for(String variable : variables_set)
                complex_reaction.addVariable(variable);

        return complex_reaction;
    }

    public void resolveMechanism(){
        String DELIMITERS = "+//-//*//\\///(//)";
        StringTokenizer splitter = new StringTokenizer(equation, DELIMITERS);
        while(splitter.hasMoreTokens()){
            String token = splitter.nextToken();
            if(!Maths.isNumeric(token))
                if(!isStringNullOrWhiteSpace(token))
                    addVariable(token.replace(" ", ""));
        }
    }

    public static boolean isStringNullOrWhiteSpace(String value){
        if (value == null) {
            return true;
        }

        for (int i = 0; i < value.length(); i++) {
            if (!Character.isWhitespace(value.charAt(i))) {
                return false;
            }
        }

        return true;
    }

    @Override
    public boolean isActive(){
        return active;
    }

    @Override
    public void setActive(boolean active){
        this.active = active;
    }

    @Override
    public String getId(){
        return id;
    }


    public void addVariable(String variable){
        if(variables_set == null)
            variables_set = new HashSet<>();
        variables_set.add(variable);
    }

    public String getEquation(){
        return equation;
    }

    public Set getVariables(){
        return variables_set;
    }
}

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

package simbiotics.library.exporters.sampler.samples;

import simbiotics.core.engine.Library;
import simbiotics.plugs.base.Sample;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iHaveMechanism;
import simbiotics.core.model.World;
import simbiotics.library.links.triggers.base.Condition;
import simbiotics.library.links.triggers.conditions.cCondition;
import simbiotics.library.structures.Pair;
import simbiotics.utils.resolvers.MechanismResolver;

import java.util.ArrayList;

/**
 * Created by jonny on 26/01/17.
 */
public class CellCondition extends Sample implements iHaveMechanism {
    public String conditions = "";
    private ArrayList<Pair<String, Condition>> conditions_list = new ArrayList<>();

    public CellCondition(){
        MechanismResolver.add(this);
    }
    public CellCondition(String conditions){
        this(conditions, conditions);
    }
    public CellCondition(String conditions, String title){
        this();
        this.title = title;
        this.conditions = conditions;

    }

    public void resolveMechanism(){
        String[] condition_array = conditions.split(" AND ");

        for(int i = 0; i < condition_array.length; i++){
            String single_condition = condition_array[i];

            boolean resolved = false;

            for(String operator : Library.valid_relations){
                if(single_condition.contains(operator.replace(" ", ""))){
                    String[] condition_tokens = single_condition.split(operator);
                    String lhs = condition_tokens[0];
                    String rhs = condition_tokens[1];
                    addCondition(new cCondition(lhs, operator, rhs));
                    resolved = true;
                    break;
                }
            }
            if(!resolved){
                Condition condition = World.getInstance().getCondition(single_condition);
                if(condition == null)
                    continue;
                addCondition(condition.getCopy());
            }
        }
    }

    public void addCondition(Condition condition){
        addCondition("AND", condition);
    }

    public void addCondition(String relation, Condition condition){
        if(conditions_list == null)
            conditions_list = new ArrayList<>();
        conditions_list.add(new Pair(relation, condition));
    }

    public double takeSample(){
        ArrayList<iAgent> cells = World.getInstance().getCellList();

        double total = 0;
        for(iAgent cell : cells){
            boolean result = true;
            for(Pair<String, Condition> condition : conditions_list){
                condition.getValue().setAgent(cell);
                result &= condition.getValue().isTrue();
            }

            if(!result)
                continue;
            total++;
        }

        return total;
    }

    public String getID(){
        return title;
    }

}
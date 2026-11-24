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

package simbiotics.library.schedules.data_collection;

import simbiotics.core.engine.Simbiotics;
import simbiotics.core.engine.Library;
import simbiotics.core.model.Model;
import simbiotics.plugs.interfaces.iDevice;
import simbiotics.core.model.World;
import simbiotics.library.devices.video.Camera;
import simbiotics.library.links.triggers.base.Condition;
import simbiotics.library.links.triggers.conditions.cCondition;
import simbiotics.library.schedules.Schedule;
import simbiotics.utils.files.FileManager;
import simbiotics.utils.resolvers.MechanismResolver;
import simbiotics.library.structures.Pair;
import simbiotics.plugs.interfaces.iHaveMechanism;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.util.ArrayList;

/**
 * Created by jonny on 26/04/16.
 */
public class SaveAndExit extends Schedule implements iHaveMechanism {

    public String conditions = "";
    protected ArrayList<Pair<String, Condition>> conditions_list;

    public SaveAndExit(){
        super("save_and_exit", true);
        MechanismResolver.add(this);
    }
    public SaveAndExit(String conditions){
        this();
        this.conditions = conditions;
    }
    public SaveAndExit getCopy(){
        SaveAndExit save_and_exit = new SaveAndExit(conditions);
        if(conditions_list != null)
            for(Pair<String, Condition> pair : conditions_list)
                save_and_exit.addCondition(pair.getKey(), pair.getValue().getCopy());

        return save_and_exit;
    }

    public void run(){
        double time = World.getInstance().getWorldTime();
        if(time < last_run + period)
            return;
        last_run = time;
        if(conditionsAreSatisfied()){
            World.getInstance().finishExporters();
            for(iDevice device : World.getInstance().getDevices().values())
                if(device instanceof Camera)
                    ((Camera) device).stop();
            FileManager.saveModelFile(World.getInstance().getModel().getClass());
            Simbiotics.exit();
        }
    }

    public boolean conditionsAreSatisfied(){
        boolean result = true;

        if(conditions_list == null)
            return true;

        if(conditions_list.size() == 1)
            return conditions_list.get(0).getValue().isTrue();

        for(int i = 0; i < conditions_list.size()-1; i++){
            Condition condition1 = conditions_list.get(i).getValue();
            Condition condition2 = conditions_list.get(i+1).getValue();
            String relation = conditions_list.get(i+1).getKey();


            result &= evaluateConditionPair(condition1, relation, condition2);
        }
        return result;
    }

    public boolean evaluateConditionPair(Condition condition1, String relation, Condition condition2){
        if(relation.equals("AND"))
            return condition1.isTrue() && condition2.isTrue();
        else
            return condition1.isTrue() || condition2.isTrue();
    }

    public static void main(String[] args){
        SaveAndExit sp = new SaveAndExit();
        sp.run();
    }
    public void init(Model model){

    }

    @Override
    public void deserialize(DataInputStream is){

    }

    @Override
    public void serialize(DataOutputStream os){

    }

    @Override
    public void resolveMechanism(){
        if(conditions == null)
            return;

        String[] condition_array = conditions.split(" AND ");

        for(int i = 0; i < condition_array.length; i++){
            String single_condition = condition_array[i];

            boolean resolved = false;

            for(String operator : Library.valid_relations){
                if(single_condition.contains(operator.replace(" ", ""))){
                    String[] condition_tokens = single_condition.split(operator);
                    String lhs = condition_tokens[0];
                    String rhs = condition_tokens[1];
                    cCondition condition = new cCondition(lhs, operator, rhs);
                    addCondition(condition);
                    condition.parseCondition();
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
}

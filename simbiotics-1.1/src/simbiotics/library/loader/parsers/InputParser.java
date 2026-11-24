/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.loader.parsers;

import cx3dp.parallelization.communication.Hosts;
import cx3dp.simulation.SimulationState;
import cx3dp.utilities.InputAction;
import cx3dp.utilities.HashT;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.scheduler.MultiThreadScheduler;
import simbiotics.loader.Loader;

import java.util.HashMap;

public class InputParser {

    public static HashT<String, InputAction> actions = new HashT<String, InputAction>();
    private static Object anyAdditionalData;

    public static void interpeteArguments(String[] args){
        if(args == null)
            return;
        if(args.length < 2)
            return;
        boolean success = true;
        int initial_index = 0;
        if(!actions.containsKey(args[0]))
            initial_index = 1;
        for(int i = initial_index; i < args.length; i += 2)
            success &= check(args[i], args[i + 1]);
        if(!success)
            showAll();
    }

    private static void showAll(){
        System.out.println("Simbiotics command line arguments are the following (they are all optional, and if provided, will override any set in the configuration file or java class): ");
        for(String optional_argument : actions.keySet())
            System.out.println(optional_argument);

        try{
            Thread.sleep(5000);
        }catch(InterruptedException e){
            e.printStackTrace();
        }
    }

    private static boolean check(String parameter, String value){
        if(!actions.containsKey(parameter)){
            System.out.println("InputParser.check() : Simbiotics does not recognise the parameter [" + parameter + "]");
            return false;
        }
        actions.get(parameter).execute(value);
        return true;
    }

    public static void addAction(String action_id, InputAction action){
        actions.put(action_id, action);
    }

    public static void loadDefault(){

        actions.put("-config", new InputAction() {
            @Override
            public void execute(String config){
                System.out.println("Loader.loadParameters() : [config file: " + config + "]");
                SimbioticsConfig.config_file = config;
                Loader.loadConfig(config);
            }
        });

        actions.put("-model", new InputAction() {
            @Override
            public void execute(String model){
                System.out.println("Loader.loadParameters() : [model file: " + model + "]");
                SimbioticsConfig.model_file = model;
            }
        });

        actions.put("-results", new InputAction() {
            @Override
            public void execute(String results_dir){
                System.out.println("Loader.loadParameters() : [results dir: " + results_dir + "]");
                SimbioticsConfig.results_dir = results_dir;
            }
        });

        actions.put("-parameters", new InputAction() {
            @Override
            public void execute(String parameters){
                System.out.println("Loader.loadParameters() : [parameter file: " + parameters + "]");
                SimbioticsConfig.parameters = parameters;
                ParameterParser.parse(parameters);
            }
        });

        actions.put("-Cworkers", new InputAction(){
            @Override
            public void execute(String opts){
                int i = Integer.parseInt(opts);
                SimbioticsConfig.complex_workers = i;
            }
        });

        actions.put("-Sworkers", new InputAction(){
            public void execute(String opts){
                int i = Integer.parseInt(opts);
                SimbioticsConfig.simple_workers= i;
            }
        });


        actions.put("-renderer_start", new InputAction() {
            public void execute(String opts){
                int i = Integer.parseInt(opts);
                addAdditionalData("start", i);
            }
        });

        actions.put("-renderer_end", new InputAction(){
            public void execute(String opts){
                int i = Integer.parseInt(opts);
                addAdditionalData("end", i);
            }
        });

        actions.put("-renderer_interval", new InputAction(){
            public void execute(String opts){
                int i = Integer.parseInt(opts);
                addAdditionalData("interval", i);
            }
        });

        actions.put("-renderer_sleep_time", new InputAction(){
            public void execute(String opts){
                int i = Integer.parseInt(opts);
                addAdditionalData("sleep_time", i);
            }
        });
        actions.put("-renderer_directory", new InputAction(){
            public void execute(String opts){
                addAdditionalData("directory", opts);
            }
        });

        actions.put("-renderer_root", new InputAction(){
            public void execute(String opts){
                addAdditionalData("root", opts);
            }
        });

        actions.put("-launch_mode", new InputAction(){
            public void execute(String opts){
                SimbioticsConfig.launch_mode = opts;
            }
        });

        actions.put("-Mhost", new InputAction(){
            public void execute(String opts){
                Hosts.setNext(opts);
            }
        });

        actions.put("-PMmax", new InputAction(){
            public void execute(String opts){
                int i = Integer.parseInt(opts);
                SimbioticsConfig.max_nodes_per_pm = i;
            }
        });

        actions.put("-Globalmin", new InputAction(){
            public void execute(String opts){
                int i = Integer.parseInt(opts);
                SimbioticsConfig.global_min = i;
            }
        });

        actions.put("-Balanceround", new InputAction(){
            public void execute(String opts){
                int i = Integer.parseInt(opts);
                SimulationState.getLocal().balanceRound = i;
            }
        });

        actions.put("-Waitdiff", new InputAction(){
            public void execute(String opts){
                int i = Integer.parseInt(opts);
                MultiThreadScheduler.diff_waiting_time = i;
            }
        });

        actions.put("-Buffsize", new InputAction(){
            public void execute(String opts){
                int i = Integer.parseInt(opts);
                SimbioticsConfig.buffer_size = i;
            }
        });

        actions.put("-SaveRound", new InputAction(){
            public void execute(String opts){
                int i = Integer.parseInt(opts);
                SimulationState.getLocal().saveround = i;
            }
        });

        actions.put("-SaveName", new InputAction() {
            public void execute(String opts){
                MultiThreadScheduler.savename = opts;
            }
        });


        actions.put("-pos_x", new InputAction(){
            public void execute(String opts){
                double i = Double.parseDouble(opts);
                addAdditionalData("pos_x", i);
            }
        });

        actions.put("-pos_y", new InputAction(){
            public void execute(String opts){
                double i = Double.parseDouble(opts);
                addAdditionalData("pos_y", i);
            }
        });

        actions.put("-pos_z", new InputAction(){
            public void execute(String opts){
                double i = Double.parseDouble(opts);
                addAdditionalData("pos_z", i);
            }
        });

        actions.put("-rot_x", new InputAction(){
            public void execute(String opts){
                double i = Double.parseDouble(opts);
                addAdditionalData("rot_x", i);
            }
        });

        actions.put("-rot_y", new InputAction(){
            public void execute(String opts){
                double i = Double.parseDouble(opts);
                addAdditionalData("rot_y", i);
            }
        });

        actions.put("-rot_z", new InputAction(){
            public void execute(String opts){
                double i = Double.parseDouble(opts);
                addAdditionalData("rot_z", i);
            }
        });

        actions.put("-scale", new InputAction(){
            public void execute(String opts){
                double i = Double.parseDouble(opts);
                addAdditionalData("scale", i);
            }
        });

        actions.put("-colour", new InputAction(){
            public void execute(String opts){
                addAdditionalData("colour", opts);
            }
        });
    }

    public static HashMap<String, Object> additonal_data = null;

    public static void addAdditionalData(String id, Object value){
        if(additonal_data == null)
            additonal_data = new HashMap<>();
        additonal_data.put(id, value);
    }

    public static HashMap<String, Object> getAnyAdditionalData(){
        return additonal_data;
    }
}


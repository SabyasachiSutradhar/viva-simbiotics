package simbiotics.library.schedules.temperature;

import simbiotics.core.model.Model;
import simbiotics.plugs.interfaces.iSchedule;
import simbiotics.core.model.World;
import simbiotics.library.schedules.Schedule;
import simbiotics.core.engine.Constants;

import java.io.DataInputStream;
import java.io.DataOutputStream;

/**
 * Created by jonny on 26/06/17.
 */
public class TemperatureSweep  extends Schedule {

    public double rate = 0;
    public double time_step = 0;

    public TemperatureSweep(){
        super("temperature_sweep", true);
    }
    public TemperatureSweep(double rate){
        this();
        this.rate = rate;
        this.time_step = Constants.get("TIME_STEP");
    }
    @Override
    public iSchedule getCopy(){
        return new TemperatureSweep(rate);
    }


    @Override
    public void init(Model model){

    }

    @Override
    public void run(){
        World.getInstance().setTemperature(World.getInstance().getTemperature() + (rate * time_step));
    }


    @Override
    public String getScheduleID(){
        return null;
    }

    @Override
    public boolean isPeriodic(){
        return false;
    }

    @Override
    public void deserialize(DataInputStream is){

    }

    @Override
    public void serialize(DataOutputStream os){

    }
}

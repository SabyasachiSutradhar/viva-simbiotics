package simbiotics.library.schedules;

import simbiotics.plugs.interfaces.iSchedule;
import simbiotics.utils.annotations.DomainBinding;
import simbiotics.utils.annotations.TypeBinding;

import java.io.DataInputStream;
import java.io.DataOutputStream;

/**
 * Created by jonny on 13/11/17.
 */
public abstract class Schedule implements iSchedule {
    @DomainBinding(target="schedules")
    public String schedule_id = "";
    @TypeBinding(type="schedules")
    public String schedule_type = "";
    public boolean periodic = false;
    public double period = 1.0;
    protected double last_run;

    public Schedule(String schedule_type, boolean periodic){
        this.schedule_id = schedule_type;
        this.schedule_type = schedule_type;
        this.periodic = periodic;
    }

    public void setScheduleID(String schedule_id){
        this.schedule_id = schedule_id;
    }

    public String getScheduleID(){
        return schedule_id;
    }

    @Override
    public String getScheduleType(){
        return schedule_type;
    }

    @Override
    public boolean isPeriodic(){
        return periodic;
    }

    @Override
    public void deserialize(DataInputStream is){

    }

    @Override
    public void serialize(DataOutputStream os){

    }
}

package me.totalfreedom.sundries.cmd;

import me.totalfreedom.sundries.powertool.PowertoolService;

public abstract class PowertoolCommand extends SundriesCommand
{
    protected final PowertoolService powertools()
    {
        return services().require(PowertoolService.class);
    }
}

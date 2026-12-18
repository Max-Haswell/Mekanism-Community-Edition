package com.gamerforea.eventhelper.nexus;

/** Заглушка для клиентской сборки: настоящий EventHelper не требуется. */
public final class NexusUtils
{
	private NexusUtils()
	{
	}

	public static ModNexusFactory getFactory()
	{
		return new ModNexusFactory(null);
	}
}

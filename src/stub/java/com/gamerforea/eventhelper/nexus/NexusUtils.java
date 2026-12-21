package com.gamerforea.eventhelper.nexus;

import com.mojang.authlib.GameProfile;

import javax.annotation.Nonnull;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Зеркало реального nexus.NexusUtils: все публичные перегрузки getFactory/getGameProfile.
 * Тела терпимые (не бросают исключений): профиль строится из @ModNexus, а если аннотации
 * нет — из имени класса. На клиенте точность профиля неважна, важна отсутствие крашей.
 */
public class NexusUtils
{
	private static final String OWN_PACKAGE = "com.gamerforea.eventhelper.";

	@Nonnull
	public static ModNexusFactory getFactory()
	{
		return getFactory(getGameProfile());
	}

	@Nonnull
	public static ModNexusFactory getFactory(@Nonnull Class<?> modNexusClass)
	{
		return getFactory(getGameProfile(modNexusClass));
	}

	@Nonnull
	public static ModNexusFactory getFactory(@Nonnull GameProfile profile)
	{
		return new ModNexusFactory(profile);
	}

	@Nonnull
	public static GameProfile getGameProfile()
	{
		for (StackTraceElement element : new Throwable().getStackTrace())
		{
			String name = element.getClassName();
			if (name.startsWith(OWN_PACKAGE))
			{
				continue;
			}
			try
			{
				Class<?> caller = Class.forName(name, false, NexusUtils.class.getClassLoader());
				if (caller.getAnnotation(ModNexus.class) != null)
				{
					return getGameProfile(caller);
				}
			}
			catch (ClassNotFoundException ignored)
			{
			}
		}
		return getGameProfile("EventHelper");
	}

	@Nonnull
	public static GameProfile getGameProfile(@Nonnull Class<?> modNexusClass)
	{
		ModNexus annotation = modNexusClass.getAnnotation(ModNexus.class);
		if (annotation == null || annotation.name().isEmpty())
		{
			return getGameProfile(modNexusClass.getSimpleName());
		}
		return annotation.uuid().isEmpty() ? getGameProfile(annotation.name()) : getGameProfile(annotation.name(), UUID.fromString(annotation.uuid()));
	}

	@Nonnull
	public static GameProfile getGameProfile(@Nonnull String fakeName)
	{
		if (fakeName.isEmpty())
		{
			fakeName = "unknown";
		}
		if (fakeName.charAt(0) != '[')
		{
			fakeName = "[" + fakeName + "]";
		}
		return getGameProfile(fakeName, UUID.nameUUIDFromBytes(fakeName.getBytes(StandardCharsets.UTF_8)));
	}

	@Nonnull
	public static GameProfile getGameProfile(@Nonnull String fakeName, @Nonnull UUID fakeId)
	{
		if (fakeName.isEmpty())
		{
			fakeName = "unknown";
		}
		if (fakeName.charAt(0) != '[')
		{
			fakeName = "[" + fakeName + "]";
		}
		return new GameProfile(fakeId, fakeName);
	}
}

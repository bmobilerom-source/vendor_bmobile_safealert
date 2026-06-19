# SafeAlert — Features

## SOS (independent toggles — enable each one you need)

| Feature | Description | Default |
|---------|-------------|---------|
| Use shake SOS | Foreground shake monitor | Off |
| Alert contacts by SMS | Named distress text + location link | Off |
| OpenStreetMap links | Privacy-friendly map URL in SMS | **On** (when Maps toggle off) |
| Google Maps links | Opt-in; only if Maps installed | Off |
| Loud siren | Looping alarm during SOS | Off |
| Call for help | Dial **112** during SOS | Off |
| Test alert | Send test SMS, test/stop siren, test call | — |
| Stop alert | Visible while siren plays | — |

## Information (offline)

- EU helplines directory (tap to dial)
- Safety tips
- DV survivor in-app guide
- Help for kids in-app guide

## Access points

- **Settings → Safety & emergency → SafeAlert**
- **Emergency information → SafeAlert**

## Not included

- No launcher icon / standalone app
- No Firebase or cloud push
- Does not replace power-button **Emergency SOS** in Settings

## SheGuard parity (local subset)

| SheGuard | SafeAlert |
|----------|-----------|
| Shake detection | Yes |
| SMS + location | Yes (Emergency Info contacts) |
| Siren | Yes (system alarm) |
| Call emergency | Yes (112, privileged dial) |
| Push notifications | No (removed) |
| Firebase account | No (removed) |
